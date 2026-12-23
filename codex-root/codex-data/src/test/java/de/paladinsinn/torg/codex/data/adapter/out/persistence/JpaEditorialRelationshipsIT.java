/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Membership;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RelatedConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reads and writes of the collection relationships against the real schema. Every test runs in a transaction that
 * is rolled back afterwards, and every entity carries a unique synthetic name, because the database is shared with
 * the other test classes.
 */
@Transactional
class JpaEditorialRelationshipsIT extends CodexDataPersistenceTestSupport {

    @Autowired
    private JpaEditorialRelationships relationships;

    @Autowired
    private EntityManager entities;

    @Test
    void groupMembersMatchTheNormalizedStoredGroup() {
        String group = unique("SYN Group");
        Perk member = perk(unique("SYN perk"), group);
        perk(unique("SYN perk"), unique("SYN Other"));
        perk(unique("SYN perk"), null);

        assertThat(relationships.groupMembers(CatalogSlugs.normalize(group))).containsExactly(member.getId());
        assertThat(relationships.groupMembers(" ")).isEmpty();
        assertThat(relationships.groupMembers(null)).isEmpty();
    }

    @Test
    void groupsMatchTheSlugSeedOrTheName() {
        PerkGroup seeded = perkGroup(unique("SYN named"), unique("syn-seed"));
        PerkGroup named = perkGroup(unique("SYN Plain"), null);

        assertThat(relationships.groups(seeded.getSlugSeed())).containsExactly(seeded.getId());
        assertThat(relationships.groups(seeded.getName())).isEmpty();
        assertThat(relationships.groups(named.getName())).containsExactly(named.getId());
        assertThat(relationships.groups("")).isEmpty();
    }

    @Test
    void perkGroupsReturnTheStoredGroupsOfTheGivenPerks() {
        String group = unique("SYN Group");
        Perk grouped = perk(unique("SYN perk"), group);
        Perk ungrouped = perk(unique("SYN perk"), null);
        perk(unique("SYN perk"), unique("SYN Group"));

        assertThat(relationships.perkGroups(Set.of(grouped.getId(), ungrouped.getId())))
                .containsExactly(Map.entry(grouped.getId(), group));
        assertThat(relationships.perkGroups(Set.of())).isEmpty();
    }

    @Test
    void unlockingPerksResolveIdsAndSlugs() {
        Perk bySlug = perk(unique("SYN perk"), null);
        Perk byId = perk(unique("SYN perk"), null);
        String slugValue = bySlug.getName().toUpperCase(java.util.Locale.ROOT);
        String idValue = byId.getId().toString();
        String unknownId = UUID.randomUUID().toString();

        Map<String, UUID> resolved = relationships.unlockingPerks(Set.of(slugValue, idValue, unknownId,
                unique("syn-missing")));

        assertThat(resolved).containsOnly(Map.entry(slugValue, bySlug.getId()), Map.entry(idValue, byId.getId()));
        assertThat(relationships.unlockingPerks(Set.of())).isEmpty();
    }

    @Test
    void listsOfAMemberAreFoundPerListArea() {
        UUID member = UUID.randomUUID();
        SpellList spellList = spellList(member);
        MiracleList miracleList = miracleList(member);
        PowerList powerList = powerList(member);
        spellList(UUID.randomUUID());

        assertThat(relationships.lists(CatalogArea.SPELL_LIST, member)).containsExactly(spellList.getId());
        assertThat(relationships.lists(CatalogArea.MIRACLE_LIST, member)).containsExactly(miracleList.getId());
        assertThat(relationships.lists(CatalogArea.POWER_LIST, member)).containsExactly(powerList.getId());
        // The @Repository exception translation wraps the IllegalArgumentException of the adapter.
        assertThatThrownBy(() -> relationships.lists(CatalogArea.PERK, member))
                .hasRootCauseInstanceOf(IllegalArgumentException.class).hasMessageContaining("No named list area PERK");
    }

    @Test
    void guardAdvancesTheRevisionAndAuditsTheRelatedRecord() {
        UUID actor = actor();
        Perk related = perk(unique("SYN perk"), null);

        relationships.guard(List.of(new Guard(CatalogArea.PERK, related.getId(), 0)), actor);

        assertThat(entities.createQuery("SELECT e.editorialRevision FROM Perk e WHERE e.id = :id", Long.class)
                .setParameter("id", related.getId()).getSingleResult()).isEqualTo(1L);
        assertThat(entities.createQuery("SELECT a.resultingRevision FROM EditorialAudit a WHERE a.targetId = :id"
                        + " AND a.action = 'relate' AND a.targetCategory = 'perk' AND a.actorId = :actor", Long.class)
                .setParameter("id", related.getId()).setParameter("actor", actor).getResultList())
                .containsExactly(1L);
    }

    @Test
    void guardRejectsAChangedRelatedRecord() {
        UUID actor = actor();
        Perk related = perk(unique("SYN perk"), null);
        List<Guard> guards = List.of(new Guard(CatalogArea.PERK, related.getId(), 7));

        assertThatThrownBy(() -> relationships.guard(guards, actor)).isInstanceOf(RelatedConflictException.class);
    }

    @Test
    void perkGroupAddsAndRemovesPerks() {
        PerkGroup group = perkGroup(unique("SYN Group"), null);
        Perk added = perk(unique("SYN perk"), null);
        Perk removed = perk(unique("SYN perk"), CatalogSlugs.normalize(group.getName()));
        Perk untouched = perk(unique("SYN perk"), "kept");

        relationships.apply(group, relations("perks", List.of(added.getId()), Set.of(removed.getId())));

        assertThat(added.getGroup()).isEqualTo(CatalogSlugs.normalize(group.getName()));
        assertThat(removed.getGroup()).isNull();
        assertThat(untouched.getGroup()).isEqualTo("kept");
    }

    @Test
    void perkGroupUsesItsSlugSeed() {
        PerkGroup group = perkGroup(unique("SYN Group"), unique("syn-seed"));
        Perk added = perk(unique("SYN perk"), null);

        relationships.apply(group, relations("perks", List.of(added.getId()), Set.of()));

        assertThat(added.getGroup()).isEqualTo(CatalogSlugs.normalize(group.getSlugSeed()));
    }

    @Test
    void perkGroupRejectsAMissingPerk() {
        PerkGroup group = perkGroup(unique("SYN Group"), null);
        Relations relations = relations("perks", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(group, relations)).isInstanceOf(RelatedConflictException.class);
    }

    @Test
    void perkMovesIntoTheAddedGroup() {
        PerkGroup group = perkGroup(unique("SYN Group"), unique("syn-seed"));
        Perk perk = perk(unique("SYN perk"), "old");

        relationships.apply(perk, relations("group", List.of(group.getId()), Set.of(UUID.randomUUID())));

        assertThat(perk.getGroup()).isEqualTo(CatalogSlugs.normalize(group.getSlugSeed()));
    }

    @Test
    void perkLeavesItsGroupWhenTheGroupIsOnlyRemoved() {
        Perk perk = perk(unique("SYN perk"), "old");

        relationships.apply(perk, relations("group", List.of(), Set.of(UUID.randomUUID())));

        assertThat(perk.getGroup()).isNull();
    }

    @Test
    void perkKeepsItsGroupWithoutAGroupChange() {
        Perk perk = perk(unique("SYN perk"), "old");

        relationships.apply(perk, relations("group", List.of(), Set.of()));

        assertThat(perk.getGroup()).isEqualTo("old");
    }

    @Test
    void perkRejectsAMissingGroup() {
        Perk perk = perk(unique("SYN perk"), null);
        Relations relations = relations("group", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(perk, relations)).isInstanceOf(RelatedConflictException.class);
    }

    @Test
    void spellJoinsAndLeavesItsLists() {
        Spell spell = persist(named(new Spell()));
        UUID other = UUID.randomUUID();
        SpellList joined = spellList(other);
        SpellList already = spellList(spell.getId());
        SpellList left = spellList(other, spell.getId());

        relationships.apply(spell, relations("lists", List.of(joined.getId(), already.getId()),
                Set.of(left.getId())));

        assertThat(joined.getSpells()).containsExactly(other, spell.getId());
        assertThat(already.getSpells()).containsExactly(spell.getId());
        assertThat(left.getSpells()).containsExactly(other);
    }

    @Test
    void miracleJoinsAndLeavesItsLists() {
        Miracle miracle = persist(named(new Miracle()));
        MiracleList joined = miracleList();
        MiracleList left = miracleList(miracle.getId());

        relationships.apply(miracle, relations("lists", List.of(joined.getId()), Set.of(left.getId())));

        assertThat(joined.getMiracles()).containsExactly(miracle.getId());
        assertThat(left.getMiracles()).isEmpty();
    }

    @Test
    void powerJoinsAndLeavesItsLists() {
        Power power = persist(named(new Power()));
        PowerList joined = powerList();
        PowerList left = powerList(power.getId());

        relationships.apply(power, relations("lists", List.of(joined.getId()), Set.of(left.getId())));

        assertThat(joined.getPowers()).containsExactly(power.getId());
        assertThat(left.getPowers()).isEmpty();
    }

    @Test
    void memberRejectsAMissingList() {
        Spell spell = persist(named(new Spell()));
        Relations relations = relations("lists", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(spell, relations)).isInstanceOf(RelatedConflictException.class);
    }

    @Test
    void listsOfAnUnsupportedMemberAreRejected() {
        Perk perk = perk(unique("SYN perk"), null);
        Relations relations = relations("lists", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(perk, relations))
                .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("Perk");
    }

    @Test
    void spellListMembersAreRemovedAndAppendedInPlace() {
        UUID first = UUID.randomUUID();
        UUID removed = UUID.randomUUID();
        UUID last = UUID.randomUUID();
        UUID added = UUID.randomUUID();
        SpellList list = spellList(first, removed, last);

        relationships.apply(list, relations("spells", List.of(added, first), Set.of(removed)));

        assertThat(list.getSpells()).containsExactly(first, last, added);
    }

    @Test
    void miracleListMembersChange() {
        UUID removed = UUID.randomUUID();
        UUID added = UUID.randomUUID();
        MiracleList list = miracleList(removed);

        relationships.apply(list, relations("miracles", List.of(added), Set.of(removed)));

        assertThat(list.getMiracles()).containsExactly(added);
    }

    @Test
    void powerListMembersChange() {
        UUID removed = UUID.randomUUID();
        UUID added = UUID.randomUUID();
        PowerList list = powerList(removed);

        relationships.apply(list, relations("powers", List.of(added), Set.of(removed)));

        assertThat(list.getPowers()).containsExactly(added);
    }

    @Test
    void membersOfAnUnsupportedCollectionAreRejected() {
        Perk perk = perk(unique("SYN perk"), null);
        Relations relations = relations("perks", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(perk, relations))
                .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("Perk");
    }

    @Test
    void perkGroupWithAnotherFieldIsRejected() {
        PerkGroup group = perkGroup(unique("SYN Group"), null);
        Relations relations = relations("spells", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(group, relations))
                .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("PerkGroup");
    }

    @Test
    void groupOfAMemberOtherThanAPerkIsRejected() {
        Spell spell = persist(named(new Spell()));
        Relations relations = relations("group", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(spell, relations))
                .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("Spell");
    }

    @Test
    void spellListUnlockingPerksAreRemovedAndAdded() {
        Perk removedBySlug = perk(unique("SYN perk"), null);
        Perk removedById = perk(unique("SYN perk"), null);
        Perk kept = perk(unique("SYN perk"), null);
        Perk added = perk(unique("SYN perk"), null);
        String unknown = unique("syn-unknown");
        SpellList list = spellList();
        list.getUnlockingPerks().addAll(Set.of(CatalogSlugs.normalize(removedBySlug.getName()),
                removedById.getId().toString(), CatalogSlugs.normalize(kept.getName()), unknown));
        persist(list);

        relationships.apply(list, relations("unlockingPerks", List.of(added.getId()),
                Set.of(removedBySlug.getId(), removedById.getId())));

        assertThat(list.getUnlockingPerks()).containsExactlyInAnyOrder(CatalogSlugs.normalize(kept.getName()),
                unknown, CatalogSlugs.normalize(added.getName()));
    }

    @Test
    void miracleListUnlockingPerksAreAddedWithoutRemoval() {
        Perk added = perk(unique("SYN perk"), null);
        MiracleList list = miracleList();
        list.getUnlockingPerks().add("kept");

        relationships.apply(list, relations("unlockingPerks", List.of(added.getId()), Set.of()));

        assertThat(list.getUnlockingPerks()).containsExactlyInAnyOrder("kept",
                CatalogSlugs.normalize(added.getName()));
    }

    @Test
    void powerListUnlockingPerksAreRemoved() {
        Perk removed = perk(unique("SYN perk"), null);
        PowerList list = powerList();
        list.getUnlockingPerks().add(CatalogSlugs.normalize(removed.getName()));

        relationships.apply(list, relations("unlockingPerks", List.of(), Set.of(removed.getId())));

        assertThat(list.getUnlockingPerks()).isEmpty();
    }

    @Test
    void unlockingPerksRejectAMissingPerk() {
        SpellList list = spellList();
        Relations relations = relations("unlockingPerks", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(list, relations)).isInstanceOf(RelatedConflictException.class);
    }

    @Test
    void unlockingPerksOfAnUnsupportedCollectionAreRejected() {
        PerkGroup group = perkGroup(unique("SYN Group"), null);
        Relations relations = relations("unlockingPerks", List.of(UUID.randomUUID()), Set.of());

        assertThatThrownBy(() -> relationships.apply(group, relations))
                .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("PerkGroup");
    }

    private static Relations relations(String field, List<UUID> add, Set<UUID> remove) {
        return new Relations(Map.of(field, new Membership(add, remove)), List.of());
    }

    private static String unique(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    private static <T extends TorgEntity> T named(T entity) {
        entity.setName(unique("SYN " + entity.getClass().getSimpleName()));
        return entity;
    }

    private <T> T persist(T entity) {
        entities.persist(entity);
        entities.flush();
        return entity;
    }

    private UUID actor() {
        return persist(new EditorialIdentity("syn-issuer", UUID.randomUUID().toString(), unique("SYN editor")))
                .getId();
    }

    private Perk perk(String name, String group) {
        Perk perk = new Perk();
        perk.setName(name);
        perk.setGroup(group);
        return persist(perk);
    }

    private PerkGroup perkGroup(String name, String slugSeed) {
        PerkGroup group = new PerkGroup();
        group.setName(name);
        group.setSlugSeed(slugSeed);
        return persist(group);
    }

    private SpellList spellList(UUID... members) {
        SpellList list = named(new SpellList());
        list.setSpells(new ArrayList<>(List.of(members)));
        list.setUnlockingPerks(new HashSet<>());
        return persist(list);
    }

    private MiracleList miracleList(UUID... members) {
        MiracleList list = named(new MiracleList());
        list.setMiracles(new ArrayList<>(List.of(members)));
        return persist(list);
    }

    private PowerList powerList(UUID... members) {
        PowerList list = named(new PowerList());
        list.setPowers(new ArrayList<>(List.of(members)));
        return persist(list);
    }
}
