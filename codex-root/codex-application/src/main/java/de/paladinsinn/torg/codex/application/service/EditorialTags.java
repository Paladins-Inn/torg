/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.TagPaths;
import de.paladinsinn.torg.codex.domain.model.Tag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Tags of catalog entries in the editorial use cases (ADR-035). Every editorial category except tags and
 * publications has the repeated reference field {@value #FIELD}. Its values are tag UUIDs, and
 * {@value #NEW_PREFIX}{@code <name>} proposes a new tag, which reuses an existing tag of the same name ignoring case.
 * Tags are public reference data, so every editor may choose any tag and create a missing one with a name of at most
 * {@value #MAX_NAME_LENGTH} characters; the entry's own write permission is checked by the caller. Labels are the
 * tag paths ({@link TagPaths}).
 */
public final class EditorialTags {
    /** Field key of an entry's tags. */
    static final String FIELD = "tags";
    /** Value prefix of a proposed new tag. */
    static final String NEW_PREFIX = "new:";
    /** Maximum length of a new tag name. */
    static final int MAX_NAME_LENGTH = 64;
    /** No tagging, for compositions without tag assignments. */
    public static final EditorialTags NONE = new EditorialTags(List::of, EntryTagPort.NONE, false);
    private static final String INVALID = "invalid";
    private final Supplier<? extends List<Tag>> tags;
    private final EntryTagPort assignments;
    private final boolean enabled;

    /**
     * @param tags all tags of the catalog, read without reader telemetry
     * @param assignments the stored tag assignments
     */
    public EditorialTags(Supplier<? extends List<Tag>> tags, EntryTagPort assignments) {
        this(tags, assignments, true);
    }

    private EditorialTags(Supplier<? extends List<Tag>> tags, EntryTagPort assignments, boolean enabled) {
        this.tags = Objects.requireNonNull(tags, "tags");
        this.assignments = Objects.requireNonNull(assignments, "assignments");
        this.enabled = enabled;
    }

    /** Whether entries of the category carry tags. */
    boolean taggable(CatalogArea area) {
        return enabled && area != CatalogArea.TAG && area != CatalogArea.PUBLICATION;
    }

    /** The field descriptors of a category with the tag field appended where entries carry tags. */
    List<Field> fields(CatalogArea area, List<Field> fields) {
        if (!taggable(area)) {
            return fields;
        }
        List<Field> all = new ArrayList<>(fields);
        all.add(new Field(FIELD, "Tags", Kind.REFERENCE, false, true, true, List.of(), List.of(),
                CatalogArea.TAG.slug(), false));
        return List.copyOf(all);
    }

    /** The change without the tag field of a taggable category, which the record fields do not know. */
    EditorialCatalog.Change withoutTags(CatalogArea area, EditorialCatalog.Change change) {
        if (!taggable(area) || !change.values().containsKey(FIELD)) {
            return change;
        }
        Map<String, Object> values = new LinkedHashMap<>(change.values());
        values.remove(FIELD);
        return new EditorialCatalog.Change(values, change.relationships());
    }

    /**
     * The entry's tags as {@code {id, name}} objects labelled with their paths and sorted by path; assignments of
     * tags that no longer exist are omitted.
     */
    List<Map<String, Object>> values(CatalogArea area, UUID entry) {
        Set<UUID> assigned = assignments.tagsOf(area, Set.of(entry)).getOrDefault(entry, Set.of());
        Map<UUID, String> paths = TagPaths.paths(tags.get());
        return assigned.stream().filter(paths::containsKey).sorted(Comparator.comparing((UUID id) -> paths.get(id))
                        .thenComparing(UUID::toString))
                .map(id -> Map.<String, Object>of("id", id.toString(), "name", paths.get(id))).toList();
    }

    /**
     * Validates the submitted tags of a taggable category.
     *
     * @param area category of the entry
     * @param change the submitted change
     * @param issues collected diagnostics
     * @return the new assignment, or {@code null} when the change does not touch the tags
     */
    EditorialCatalogWritePort.Tagging prepare(CatalogArea area, EditorialCatalog.Change change, List<Issue> issues) {
        if (!taggable(area) || !change.values().containsKey(FIELD)) {
            return null;
        }
        Object submitted = change.values().get(FIELD);
        if (submitted != null && !(submitted instanceof List<?>)) {
            issues.add(new Issue(FIELD, "type", "Expected a list of tags."));
            return null;
        }
        List<Tag> known = tags.get();
        Set<UUID> assigned = new LinkedHashSet<>();
        Map<String, String> created = new LinkedHashMap<>();
        for (Object item : submitted == null ? List.of() : (List<?>) submitted) {
            String value = item == null ? "" : String.valueOf(item).strip();
            if (value.isEmpty()) {
                continue;
            }
            if (value.startsWith(NEW_PREFIX)) {
                String name = value.substring(NEW_PREFIX.length()).strip();
                if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
                    issues.add(new Issue(FIELD, INVALID, "A new tag needs a name of 1 to " + MAX_NAME_LENGTH
                            + " characters."));
                    continue;
                }
                known.stream().filter(tag -> tag.name().equalsIgnoreCase(name)).findFirst().ifPresentOrElse(
                        tag -> assigned.add(tag.id()), () -> created.putIfAbsent(name.toLowerCase(Locale.ROOT), name));
                continue;
            }
            UUID id;
            try {
                id = UUID.fromString(value);
            } catch (IllegalArgumentException malformed) {
                issues.add(new Issue(FIELD, "type", "Expected tag UUIDs or new tag names."));
                continue;
            }
            if (known.stream().noneMatch(tag -> tag.id().equals(id))) {
                issues.add(new Issue(FIELD, "unknown-reference", "A selected record does not exist."));
                continue;
            }
            assigned.add(id);
        }
        return new EditorialCatalogWritePort.Tagging(assigned, List.copyOf(created.values()));
    }

    /** One page of tags whose name contains the query, sorted by path, each keyed and identified by its UUID. */
    EditorialCatalog.Page choices(EditorialCatalog.ChoiceQuery query) {
        String filter = query.query() == null ? "" : query.query().strip().toLowerCase(Locale.ROOT);
        List<Tag> all = tags.get();
        Map<UUID, String> paths = TagPaths.paths(all);
        List<EditorialCatalog.Summary> matches = all.stream()
                .filter(tag -> tag.name().toLowerCase(Locale.ROOT).contains(filter))
                .sorted(Comparator.comparing((Tag tag) -> paths.get(tag.id())).thenComparing(tag -> tag.id().toString()))
                .map(tag -> new EditorialCatalog.Summary(CatalogArea.TAG.slug(), tag.id(), paths.get(tag.id()),
                        tag.id().toString())).toList();
        List<EditorialCatalog.Summary> page = matches.stream().skip(query.offset()).limit(query.limit()).toList();
        Integer next = matches.size() > query.offset() + query.limit() ? query.offset() + query.limit() : null;
        return new EditorialCatalog.Page(page, next);
    }
}
