/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Membership;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RelatedConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.data.model.Miracle;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.Perk;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.model.Power;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.Spell;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.model.TorgEntity;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JPA implementation of the collection relationships (T034, T060): perk-group membership through
 * {@code torg_perk.perk_group}, ordered list members and the slug sets of unlocking perks (ADR-018), changed from
 * the collection or from the member (the lists of a spell, miracle or power and the group of a perk). Reads return
 * identities only. Writes run inside the editorial writer's transaction: related records are compared and
 * advanced first and audited with the {@code relate} action, then only the named members change. Hidden members,
 * member products and every other field stay untouched; any failure rolls the whole save back.
 */
@Repository
@RequiredArgsConstructor
public class JpaEditorialRelationships implements EditorialRelationshipLookup {
    private static final String RELATE_ACTION = "relate";
    private static final String PERKS = "perks";
    private static final String UNLOCKING_PERKS = "unlockingPerks";
    private static final String GROUP = "group";
    private static final String LISTS = "lists";
    private final EntityManager entities;
    private final JpaEditorialAuditAdapter audit;

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> groupMembers(String groupSlug) {
        String slug = CatalogSlugs.normalize(groupSlug);
        if (slug.isEmpty()) {
            return Set.of();
        }
        return perkGroupRows(null).entrySet().stream().filter(row -> slug.equals(CatalogSlugs.normalize(row.getValue())))
                .map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> groups(String groupValue) {
        String slug = CatalogSlugs.normalize(groupValue);
        if (slug.isEmpty()) {
            return Set.of();
        }
        return entities.createQuery("SELECT g.id, g.slugSeed, g.name FROM PerkGroup g", Object[].class).getResultList()
                .stream().filter(row -> slug.equals(CatalogSlugs.normalize(CatalogSlugs.seedOrName((String) row[1],
                        (String) row[2])))).map(row -> (UUID) row[0]).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> perkGroups(Set<UUID> perks) {
        return perks.isEmpty() ? Map.of() : Map.copyOf(perkGroupRows(perks));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, UUID> unlockingPerks(Set<String> values) {
        if (values.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> slugs = perkSlugs();
        Map<String, UUID> bySlug = new HashMap<>();
        slugs.forEach((id, slug) -> bySlug.put(slug, id));
        Map<String, UUID> resolved = new LinkedHashMap<>();
        for (String value : values) {
            UUID perk = CatalogSlugs.tryParseUuid(value).filter(slugs::containsKey)
                    .orElseGet(() -> bySlug.get(CatalogSlugs.normalize(value)));
            if (perk != null) {
                resolved.put(value, perk);
            }
        }
        return resolved;
    }

    @Override
    @Transactional(readOnly = true)
    // java:S2077: the JPQL names only the entity class of an enum CatalogArea and a member collection from a switch
    // over it; every value is a bound parameter. No caller input reaches the query text.
    @SuppressWarnings("java:S2077")
    public Set<UUID> lists(CatalogArea listArea, UUID member) {
        String members = switch (listArea) {
            case SPELL_LIST -> "spells";
            case MIRACLE_LIST -> "miracles";
            case POWER_LIST -> "powers";
            default -> throw new IllegalArgumentException("No named list area " + listArea);
        };
        return Set.copyOf(entities.createQuery("SELECT DISTINCT l.id FROM " + JpaEditorialCatalogWriter.entity(listArea)
                + " l JOIN l." + members + " m WHERE m = :member", UUID.class).setParameter("member", member)
                .getResultList());
    }

    /**
     * Compares and advances the revisions of the related records a save touches and audits each of them. Must run
     * before any of them is loaded in the transaction.
     *
     * @param guards related records with the revisions the validation was based on
     * @param actor local editor UUID for the audit entries
     * @throws RelatedConflictException when a related record changed meanwhile
     */
    @Transactional(propagation = Propagation.MANDATORY)
    // java:S2077: the JPQL names only the entity class of an enum CatalogArea; every value is a bound parameter.
    // No caller input reaches the query text.
    @SuppressWarnings("java:S2077")
    public void guard(List<Guard> guards, UUID actor) {
        for (Guard guard : guards) {
            int advanced = entities.createQuery("UPDATE " + JpaEditorialCatalogWriter.entity(guard.area())
                            + " e SET e.editorialRevision = e.editorialRevision + 1"
                            + " WHERE e.id = :id AND e.editorialRevision = :expected")
                    .setParameter("id", guard.id()).setParameter("expected", guard.expectedRevision()).executeUpdate();
            if (advanced != 1) {
                throw new RelatedConflictException();
            }
            audit.append(actor, guard.area().singularTag(), guard.id(), RELATE_ACTION, guard.expectedRevision() + 1);
        }
    }

    /**
     * Applies the membership deltas to a managed entity whose identity and slug seed are already final.
     *
     * @param collection the managed perk group or list, or the managed spell, miracle, power or perk on the member side
     * @param relations the authorized relationship changes
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void apply(Object collection, Relations relations) {
        relations.memberships().forEach((field, membership) -> {
            if (collection instanceof PerkGroup group && PERKS.equals(field)) {
                perks(group, membership);
            } else if (collection instanceof Perk perk && GROUP.equals(field)) {
                group(perk, membership);
            } else if (LISTS.equals(field)) {
                lists(collection, membership);
            } else if (UNLOCKING_PERKS.equals(field)) {
                unlocking(unlockingOf(collection), membership);
            } else {
                members(membersOf(collection), membership);
            }
        });
    }

    private static Set<String> unlockingOf(Object collection) {
        return switch (collection) {
            case SpellList list -> list.getUnlockingPerks();
            case MiracleList list -> list.getUnlockingPerks();
            case PowerList list -> list.getUnlockingPerks();
            default -> throw unsupported(collection);
        };
    }

    private static List<UUID> membersOf(Object collection) {
        return switch (collection) {
            case SpellList list -> list.getSpells();
            case MiracleList list -> list.getMiracles();
            case PowerList list -> list.getPowers();
            default -> throw unsupported(collection);
        };
    }

    private static UnsupportedOperationException unsupported(Object collection) {
        return new UnsupportedOperationException("No relationship of " + collection.getClass().getSimpleName());
    }

    /** Moves the perk into the added group, or out of its group when the group is only removed. */
    private void group(Perk perk, Membership membership) {
        if (!membership.add().isEmpty()) {
            PerkGroup group = entities.find(PerkGroup.class, membership.add().getFirst());
            if (group == null) {
                throw new RelatedConflictException();
            }
            perk.setGroup(CatalogSlugs.normalize(CatalogSlugs.seedOrName(group.getSlugSeed(), group.getName())));
        } else if (!membership.remove().isEmpty()) {
            perk.setGroup(null);
        }
    }

    /** Appends the member to the added lists and removes it from the removed ones, keeping every other entry. */
    private void lists(Object member, Membership membership) {
        Class<?> type = switch (member) {
            case Spell ignored -> SpellList.class;
            case Miracle ignored -> MiracleList.class;
            case Power ignored -> PowerList.class;
            default -> throw unsupported(member);
        };
        UUID id = ((TorgEntity) member).getId();
        membership.add().forEach(list -> {
            List<UUID> members = membersOf(list(type, list));
            if (!members.contains(id)) {
                members.add(id);
            }
        });
        membership.remove().forEach(list -> membersOf(list(type, list)).removeIf(id::equals));
    }

    private Object list(Class<?> type, UUID id) {
        Object list = entities.find(type, id);
        if (list == null) {
            throw new RelatedConflictException();
        }
        return list;
    }

    /** Moves the added perks into the group and takes the removed ones out of any group; nothing else changes. */
    private void perks(PerkGroup group, Membership membership) {
        String slug = CatalogSlugs.normalize(CatalogSlugs.seedOrName(group.getSlugSeed(), group.getName()));
        membership.add().forEach(id -> perk(id).setGroup(slug));
        membership.remove().forEach(id -> perk(id).setGroup(null));
    }

    private Perk perk(UUID id) {
        Perk perk = entities.find(Perk.class, id);
        if (perk == null) {
            throw new RelatedConflictException();
        }
        return perk;
    }

    /** Removes the named members wherever they occur and appends the added ones, keeping every other position. */
    private static void members(List<UUID> members, Membership membership) {
        members.removeIf(membership.remove()::contains);
        membership.add().stream().filter(id -> !members.contains(id)).forEach(members::add);
    }

    /** Removes stored values resolving to removed perks and adds the canonical reader slugs of added perks. */
    private void unlocking(Set<String> stored, Membership membership) {
        if (!membership.remove().isEmpty()) {
            Map<String, UUID> resolved = unlockingPerks(Set.copyOf(stored));
            stored.removeIf(value -> membership.remove().contains(resolved.get(value)));
        }
        Map<UUID, String> slugs = perkSlugs();
        for (UUID id : membership.add()) {
            String slug = slugs.get(id);
            if (slug == null) {
                throw new RelatedConflictException();
            }
            stored.add(slug);
        }
    }

    /** Canonical reader slugs of all perks, resolved with the reader's collision rules and stable seeds. */
    private Map<UUID, String> perkSlugs() {
        List<Object[]> rows = entities.createQuery("SELECT e.id, COALESCE(e.slugSeed, e.name) FROM Perk e",
                Object[].class).getResultList();
        return CatalogSlugs.resolveCanonicalSlugs(rows, row -> (UUID) row[0], row -> (String) row[1]);
    }

    /** Stored group values of perks with a group, optionally restricted to the given perks. */
    private Map<UUID, String> perkGroupRows(Set<UUID> perks) {
        var builder = entities.getCriteriaBuilder();
        var query = builder.createTupleQuery();
        var perk = query.from(Perk.class);
        var restriction = builder.isNotNull(perk.get(GROUP));
        query.multiselect(perk.<UUID>get("id"), perk.<String>get(GROUP))
                .where(perks == null ? restriction : builder.and(restriction, perk.get("id").in(perks)));
        Map<UUID, String> groups = new HashMap<>();
        for (Tuple row : entities.createQuery(query).getResultList()) {
            groups.put(row.get(0, UUID.class), row.get(1, String.class));
        }
        return groups;
    }
}
