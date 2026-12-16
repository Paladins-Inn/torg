/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.ChoiceQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Page;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.RelationDelta;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Summary;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Membership;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.application.service.EditorialFields.Prop;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Perk;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static de.paladinsinn.torg.codex.application.service.EditorialFields.GROUP;
import static de.paladinsinn.torg.codex.application.service.EditorialFields.LISTS;
import static de.paladinsinn.torg.codex.application.service.EditorialFields.PERKS;
import static de.paladinsinn.torg.codex.application.service.EditorialFields.UNLOCKING_PERKS;

/**
 * Shared eligibility and member-delta validation of collection relationships (US3, FR-019): the perks of a perk
 * group, the members of spell, miracle and power lists and the unlocking perks of lists, and from the member side
 * the named lists of a spell, miracle or power and the single group of a perk. Deltas name related records by UUID.
 * Every added or removed record must exist in the relationship's typed target area and be editable by the caller;
 * a perk that moves to another group also requires its previous group to be editable, whichever side moves it.
 * Missing, wrong-category and out-of-scope records are reported identically, so no hidden record is disclosed.
 * Values list the related records the caller may read and whether the caller may edit them; hidden ones are never
 * listed and stay untouched, because only the named records change. Every related record a save changes (moved
 * perks, their previous and new groups and the lists a member joins or leaves) is guarded by its revision, which the
 * save compares and advances in its transaction.
 */
@RequiredArgsConstructor
public final class EditorialRelationships {
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String EDITABLE = "editable";
    private static final Comparator<CatalogEntry> BY_NAME = Comparator.comparing(CatalogEntry::name,
            String.CASE_INSENSITIVE_ORDER).thenComparing(CatalogEntry::id);
    private final EditorialSources sources;
    private final EditorialRelationshipLookup lookup;
    private final EditorialCatalogWritePort revisions;

    /**
     * Relationship values of a record: the related records the caller may read as {@code {id, name, editable}}
     * objects, list members in their stored order and everything else by name.
     *
     * @param entry the record, already authorized
     * @param write effective editorial write grants, deciding whether a related record may be removed
     * @return values keyed by relationship field
     */
    Map<String, Object> values(CatalogEntry entry, EditorialScope.Grants write) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Prop prop : EditorialFields.relationships(entry.catalogArea())) {
            List<CatalogEntry> members = new ArrayList<>();
            for (UUID id : stored(prop, entry)) {
                source(target(prop)).detail(id).ifPresent(members::add);
            }
            if (!ordered(prop)) {
                members.sort(BY_NAME);
            }
            values.put(prop.key(), members.stream().map(member -> value(member, write.allows(member))).toList());
        }
        return values;
    }

    /**
     * Validates the relationship deltas of a creation or update and resolves the related records to guard.
     *
     * @param area category of the collection
     * @param saved stored collection, or {@code null} on creation
     * @param deltas submitted deltas keyed by field; unknown keys were reported by the field merge
     * @param grants effective editorial write grants
     * @param issues collected diagnostics
     * @return the authorized changes for the write port
     */
    Relations prepare(CatalogArea area, CatalogEntry saved, Map<String, RelationDelta> deltas,
                      EditorialScope.Grants grants, List<Issue> issues) {
        Map<String, Membership> memberships = new LinkedHashMap<>();
        Map<UUID, Guard> guards = new LinkedHashMap<>();
        for (var submitted : deltas.entrySet()) {
            Optional<Prop> found = EditorialFields.relationship(area, submitted.getKey());
            RelationDelta delta = submitted.getValue();
            if (found.isEmpty() || delta.add().isEmpty() && delta.remove().isEmpty()) {
                continue;
            }
            Prop prop = found.get();
            Set<Issue> problems = new LinkedHashSet<>();
            if (delta.add().stream().anyMatch(delta.remove()::contains)) {
                problems.add(EditorialCodecs.issue(prop.key(), "conflicting",
                        "A record cannot be added and removed in the same change."));
            }
            Set<UUID> current = Set.copyOf(stored(prop, saved));
            if (GROUP.equals(prop.key()) && delta.add().size() > 1) {
                problems.add(EditorialCodecs.issue(prop.key(), "single", "Choose at most one group."));
            }
            for (UUID id : delta.add()) {
                check(prop, id, grants, problems, guards).ifPresent(member -> {
                    if (current.contains(id)) {
                        problems.add(EditorialCodecs.issue(prop.key(), "duplicate", "A selected record is already a member."));
                    } else if (PERKS.equals(prop.key())) {
                        previous(prop, (Perk) member, grants, problems, guards);
                    } else if (GROUP.equals(prop.key())) {
                        // The perk leaves its current group, which must be editable and is guarded as well.
                        current.stream().filter(group -> !delta.remove().contains(group))
                                .forEach(group -> check(prop, group, grants, problems, guards));
                    }
                });
            }
            for (UUID id : delta.remove()) {
                check(prop, id, grants, problems, guards).filter(member -> !current.contains(id)).ifPresent(member ->
                        problems.add(EditorialCodecs.issue(prop.key(), "not-member", "A selected record is not a member.")));
            }
            issues.addAll(problems);
            memberships.put(prop.key(), new Membership(List.copyOf(delta.add()), delta.remove()));
        }
        return new Relations(memberships, List.copyOf(guards.values()));
    }

    /**
     * Eligible targets of a relationship field, filtered and checked before paging: editable records of the target
     * area that are not yet related and, for perk groups, whose previous group is editable as well. A perk is only
     * offered other groups while its current group is editable. Searching stops once the requested page and the
     * presence of a next page are known.
     *
     * @param prop relationship field
     * @param saved stored collection, already authorized, or {@code null} for a creation
     * @param query lookup
     * @param write effective editorial write grants
     * @param read effective editorial read grants, which already filtered the searched records
     * @return the page of choices
     */
    Page choices(Prop prop, CatalogEntry saved, ChoiceQuery query, EditorialScope.Grants write,
                 EditorialScope.Grants read) {
        CatalogArea target = target(prop);
        Set<UUID> current = Set.copyOf(stored(prop, saved));
        if (GROUP.equals(prop.key()) && current.stream().anyMatch(group -> source(CatalogArea.PERK_GROUP).detail(group)
                .filter(write::allows).isEmpty())) {
            return new Page(List.of(), null);
        }
        boolean narrower = !write.chief() && (read.chief() || !write.publicationIds().containsAll(read.publicationIds()));
        String own = saved == null ? null : saved.slug();
        Map<String, Boolean> editableGroups = new HashMap<>();
        List<EditorialSummary> candidates = new ArrayList<>();
        int wanted = query.offset() + query.limit();
        Integer offset = 0;
        while (offset != null && candidates.size() <= wanted) {
            var page = source(target).search(query.query(), offset, EditorialCatalog.MAX_PAGE_SIZE);
            List<EditorialSummary> hits = new ArrayList<>(page.items());
            hits.removeIf(hit -> current.contains(hit.id())
                    || narrower && source(target).detail(hit.id()).filter(write::allows).isEmpty());
            if (PERKS.equals(prop.key()) && !hits.isEmpty()) {
                Map<UUID, String> groups = lookup.perkGroups(hits.stream().map(EditorialSummary::id)
                        .collect(Collectors.toSet()));
                hits.removeIf(hit -> {
                    String slug = CatalogSlugs.normalize(groups.get(hit.id()));
                    return !slug.isEmpty() && !slug.equals(own) && !editableGroups.computeIfAbsent(slug,
                            value -> lookup.groups(value).stream().allMatch(group -> source(CatalogArea.PERK_GROUP)
                                    .detail(group).filter(write::allows).isPresent()));
                });
            }
            candidates.addAll(hits);
            offset = page.nextOffset();
        }
        List<Summary> items = candidates.stream().skip(query.offset()).limit(query.limit())
                .map(hit -> new Summary(target.slug(), hit.id(), hit.name())).toList();
        Integer next = candidates.size() > wanted ? wanted : null;
        return new Page(items, next);
    }

    /**
     * Resolves a named record in the target area and checks that the caller may change it. Records the save changes
     * (perks of a group, the lists of a member and the groups of a perk) are guarded with the revision read before
     * the record, so a concurrent change makes the save fail.
     */
    private Optional<CatalogEntry> check(Prop prop, UUID id, EditorialScope.Grants grants, Set<Issue> problems,
                                         Map<UUID, Guard> guards) {
        CatalogArea target = target(prop);
        var revision = revisions.revision(target, id);
        Optional<CatalogEntry> member = revision.isPresent()
                ? source(target).detail(id).filter(grants::allows) : Optional.empty();
        if (member.isEmpty()) {
            problems.add(unavailable(prop));
        } else if (guarded(prop)) {
            guards.putIfAbsent(id, new Guard(target, id, revision.getAsLong()));
        }
        return member;
    }

    /** Checks and guards the groups a perk leaves when it moves into the edited group. */
    private void previous(Prop prop, Perk perk, EditorialScope.Grants grants, Set<Issue> problems,
                          Map<UUID, Guard> guards) {
        if (CatalogSlugs.normalize(perk.group()).isEmpty()) {
            return;
        }
        for (UUID group : lookup.groups(perk.group())) {
            var revision = revisions.revision(CatalogArea.PERK_GROUP, group);
            if (revision.isEmpty() || source(CatalogArea.PERK_GROUP).detail(group).filter(grants::allows).isEmpty()) {
                problems.add(unavailable(prop));
            } else {
                guards.putIfAbsent(group, new Guard(CatalogArea.PERK_GROUP, group, revision.getAsLong()));
            }
        }
    }

    /** All stored members of a relationship, hidden ones included, without duplicates. */
    @SuppressWarnings("unchecked")
    private List<UUID> stored(Prop prop, CatalogEntry entry) {
        if (entry == null) {
            return List.of();
        }
        if (PERKS.equals(prop.key())) {
            return List.copyOf(lookup.groupMembers(entry.slug()));
        }
        if (LISTS.equals(prop.key())) {
            return List.copyOf(lookup.lists(target(prop), entry.id()));
        }
        if (GROUP.equals(prop.key())) {
            return List.copyOf(lookup.groups(((Perk) entry).group()));
        }
        Object value = prop.getter().apply(entry);
        if (UNLOCKING_PERKS.equals(prop.key())) {
            Set<String> slugs = value == null ? Set.of() : Set.copyOf((Collection<String>) value);
            return List.copyOf(new LinkedHashSet<>(lookup.unlockingPerks(slugs).values()));
        }
        return value == null ? List.of() : List.copyOf(new LinkedHashSet<>((Collection<UUID>) value));
    }

    /** Whether the relationship keeps its members in a stored order: the members of a list. */
    private static boolean ordered(Prop prop) {
        return !Set.of(PERKS, UNLOCKING_PERKS, LISTS, GROUP).contains(prop.key());
    }

    /** Whether the named records themselves change, so their revisions are compared and advanced. */
    private static boolean guarded(Prop prop) {
        return Set.of(PERKS, LISTS, GROUP).contains(prop.key());
    }

    private static Issue unavailable(Prop prop) {
        return EditorialCodecs.issue(prop.key(), "unavailable",
                "A selected record does not exist or cannot be changed within your editorial scope.");
    }

    private static Map<String, Object> value(CatalogEntry member, boolean editable) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put(ID, member.id().toString());
        value.put(NAME, member.name());
        value.put(EDITABLE, editable);
        return value;
    }

    private static CatalogArea target(Prop prop) {
        return CatalogArea.fromPathSegment(prop.targetArea()).orElseThrow();
    }

    private EditorialSources.Source source(CatalogArea area) {
        return sources.source(area).orElseThrow(EditorialCatalogException::notFound);
    }
}
