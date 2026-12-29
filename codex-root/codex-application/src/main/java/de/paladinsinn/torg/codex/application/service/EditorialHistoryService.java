/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort.RecordedChange;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The changes of a catalog entry within the editorial scope (ADR-025, ADR-066). The present entry and both states of a
 * comparison must lie within the grants of the caller; otherwise the answer is the one of a missing entry (fail closed).
 *
 * <p>The descriptors of {@link EditorialFields} are the list of the visible fields. A field of the change log without a
 * descriptor stays hidden, and related records show only within the scope, as in the editor.</p>
 */
@RequiredArgsConstructor
public class EditorialHistoryService implements EditorialHistoryQuery {
    /** The descriptors that differ in their name from the field of the entry. */
    static final Map<String, String> KEYS = Map.of("products", EditorialFields.PUBLICATIONS, "priceMoney", "price",
            "priceInfluence", "price");

    private final EditorialSources sources;
    private final EditorialPermissionsPort permissions;
    private final EditorialRelationships relationships;
    private final EditorialHistoryPort history;

    @Override
    public Revisions revisions(String area, UUID id, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw EditorialCatalogException.invalid(List.of(new Issue(page < 0 ? "page" : "size", "range",
                    "The page is outside the allowed range.")));
        }
        CatalogArea category = authorized(area, id);
        var grants = permissions.current();
        var found = history.revisions(category, id, page, size);
        return new Revisions(found.content().stream().map(revision -> new Revision(revision.revision(),
                revision.created(), revision.actor(), revision.kind(), grants.chief()
                        || history.change(category, id, revision.revision()).filter(change -> readable(change, grants))
                        .isPresent())).toList(), found.total());
    }

    @Override
    public Changes changes(String area, UUID id, long revision) {
        CatalogArea category = authorized(area, id);
        var grants = permissions.current();
        RecordedChange change = history.change(category, id, revision).filter(found -> readable(found, grants))
                .orElseThrow(EditorialCatalogException::notFound);
        Set<String> changed = change.fields().stream().map(field -> KEYS.getOrDefault(field, field))
                .collect(Collectors.toSet());
        List<Field> fields = EditorialFields.fields(category, false, grants.chief()).stream()
                .filter(field -> changed.contains(field.key())).toList();
        Map<String, Object> before = values(change.before(), fields);
        Map<String, Object> after = values(change.after(), fields);
        List<Change> changes = new ArrayList<>();
        for (Field field : fields) {
            Object former = value(field, before);
            Object present = value(field, after);
            if (!Objects.equals(former, present)) {
                changes.add(new Change(field, former, present));
            }
        }
        return new Changes(revision, change.kind(), change.previousKnown(), changes);
    }

    /** The present entry decides whether the caller has the entry in the editor at all. */
    private CatalogArea authorized(String area, UUID id) {
        CatalogArea category = CatalogArea.fromPathSegment(area).filter(EditorialFields::supported)
                .orElseThrow(EditorialCatalogException::notFound);
        sources.source(category).flatMap(source -> source.detail(id)).orElseThrow(EditorialCatalogException::notFound);
        return category;
    }

    /** Every state of the comparison lies within the scope; a comparison without any state is not readable. */
    private static boolean readable(RecordedChange change, EditorialScope.Grants grants) {
        List<CatalogEntry> states = Stream.of(change.before(), change.after()).filter(Objects::nonNull).toList();
        return !states.isEmpty() && states.stream().allMatch(grants::allows);
    }

    private Map<String, Object> values(CatalogEntry entry, List<Field> fields) {
        if (entry == null) {
            return Map.of();
        }
        Map<String, Object> values = new LinkedHashMap<>(EditorialFields.values(entry));
        if (fields.stream().anyMatch(Field::relationship)) {
            values.putAll(relationships.values(entry));
        }
        return values;
    }

    /** An empty value is {@code null}. The change log keeps no order of the plain lists, so they are sorted. */
    private static Object value(Field field, Map<String, Object> values) {
        Object value = values.get(field.key());
        if (value instanceof Collection<?> items) {
            if (items.isEmpty()) {
                return null;
            }
            return field.relationship() ? value : items.stream().sorted(Comparator.comparing(String::valueOf)).toList();
        }
        return "".equals(value) ? null : value;
    }
}
