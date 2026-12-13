/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.ChoiceQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Purpose;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.RelationDelta;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Summary;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialPage;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Membership;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.application.service.EditorialFields.Prop;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.group;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.perk;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.query;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.restricted;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spellList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Collection relationships (FR-019): values list only readable related records with their editability, member deltas
 * are validated against existence, scope and current membership and guard every record a save changes, and choices
 * offer only editable records that are not yet related.
 */
class EditorialRelationshipsTest {

    private static final String AYSLE = "sourcebook-aysle";
    private static final String THARKOLD = "sourcebook-tharkold";
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final EditorialScope.Grants AYSLE_ONLY = new EditorialScope.Grants(false, Set.of(AYSLE));
    private static final long REVISION = 7L;

    private final PerkGroup aysleGroup = group("Aysle Group", Set.of(AYSLE));
    private final PerkGroup tharkoldGroup = group("Tharkold Group", Set.of(THARKOLD));
    private final Perk freePerk = perk("Zeal", Set.of(AYSLE), null, null);
    private final Perk aysleMember = perk("Ardor", Set.of(AYSLE), "Aysle Group", null);
    private final Perk tharkoldMember = perk("Cyber Edge", Set.of(AYSLE), "tharkold-group", null);
    private final Perk tharkoldMember2 = perk("Cyber Reflex", Set.of(AYSLE), "tharkold-group", null);
    private final Perk hiddenPerk = perk("Hidden", Set.of(THARKOLD), null, null);
    private final Spell alpha = spell("Alpha", Set.of(AYSLE), null);
    private final Spell beta = spell("Beta", Set.of(AYSLE), null);
    private final Spell gamma = spell("Gamma", Set.of(AYSLE), null);
    private final Spell hiddenSpell = spell("Hidden", Set.of(THARKOLD), null);
    private final SpellList aysleList = spellList("Aysle Lore", Set.of(AYSLE),
            List.of(beta.id(), alpha.id(), hiddenSpell.id(), beta.id()));
    private final UUID unknown = id("unknown");

    private EditorialScope.Grants read = CHIEF;
    private final EditorialPermissionsPort permissions = operation -> read;
    private final EditorialRelationshipLookup lookup = mock(EditorialRelationshipLookup.class);
    private final EditorialCatalogWritePort revisions = mock(EditorialCatalogWritePort.class);
    private final List<UUID> existing = new ArrayList<>();
    private EditorialRelationships relationships;

    @BeforeEach
    void setUp() {
        EditorialSources sources = EditorialSources.builder(query(List.of()), permissions)
                .restricted(CatalogArea.PERK_GROUP, restricted(EntityType.GROUP, List.of(aysleGroup, tharkoldGroup),
                        permissions))
                .restricted(CatalogArea.PERK, restricted(EntityType.PERK, List.of(freePerk, aysleMember,
                        tharkoldMember, tharkoldMember2, hiddenPerk), permissions))
                .restricted(CatalogArea.SPELL, restricted(EntityType.SPELL, List.of(alpha, beta, gamma, hiddenSpell),
                        permissions))
                .restricted(CatalogArea.SPELL_LIST, restricted(EntityType.SPELL_LIST, List.of(aysleList), permissions))
                .build();
        relationships = new EditorialRelationships(sources, lookup, revisions);
        existing.addAll(List.of(aysleGroup.id(), tharkoldGroup.id(), freePerk.id(), aysleMember.id(),
                tharkoldMember.id(), hiddenPerk.id(), alpha.id(), beta.id(), gamma.id(), hiddenSpell.id(),
                aysleList.id()));
        when(revisions.revision(any(), any())).thenAnswer(invocation -> existing.contains(invocation.<UUID>getArgument(1))
                ? OptionalLong.of(REVISION) : OptionalLong.empty());
        when(lookup.groups("Aysle Group")).thenReturn(Set.of(aysleGroup.id()));
        when(lookup.groups("aysle-group")).thenReturn(Set.of(aysleGroup.id()));
        when(lookup.groups("tharkold-group")).thenReturn(Set.of(tharkoldGroup.id()));
    }

    private static Prop prop(final CatalogArea area, final String key) {
        return EditorialFields.relationship(area, key).orElseThrow();
    }

    private static Map<String, Object> value(final UUID id, final String name, final boolean editable) {
        return Map.of("id", id.toString(), "name", name, "editable", editable);
    }

    private static ChoiceQuery choice(final int offset, final int limit) {
        return new ChoiceQuery(Purpose.RELATIONSHIP, null, null, null, offset, limit);
    }

    @Test
    void listValuesKeepTheStoredMemberOrderAndSortUnlockingPerksByName() {
        read = AYSLE_ONLY;
        SpellList list = new SpellList(aysleList.id(), aysleList.name(), null, Set.of(AYSLE), Set.of(),
                Set.of("zeal", "ardor"), aysleList.spells(), null, null, null, null);
        when(lookup.unlockingPerks(Set.of("zeal", "ardor"))).thenReturn(Map.of("zeal", freePerk.id(),
                "ardor", aysleMember.id()));

        Map<String, Object> values = relationships.values(list, AYSLE_ONLY);

        assertThat(values).containsOnlyKeys("unlockingPerks", "spells");
        assertThat(values.get("spells")).isEqualTo(List.of(value(beta.id(), "Beta", true),
                value(alpha.id(), "Alpha", true)));
        assertThat(values.get("unlockingPerks")).isEqualTo(List.of(value(aysleMember.id(), "Ardor", true),
                value(freePerk.id(), "Zeal", true)));
        assertThat(relationships.values(list, EditorialScope.Grants.NONE).get("spells"))
                .isEqualTo(List.of(value(beta.id(), "Beta", false), value(alpha.id(), "Alpha", false)));
    }

    @Test
    void missingListMembersAndUnlockingPerksAreEmptyValues() {
        SpellList empty = new SpellList(id("list:empty"), "Empty", null, Set.of(AYSLE), null, null, null, null, null,
                null, null);

        Map<String, Object> values = relationships.values(empty, CHIEF);

        assertThat(values.get("spells")).isEqualTo(List.of());
        assertThat(values.get("unlockingPerks")).isEqualTo(List.of());
        verify(lookup).unlockingPerks(Set.of());
    }

    @Test
    void groupMembersPerkGroupsAndSpellListsAreResolvedThroughTheLookup() {
        when(lookup.groupMembers("aysle-group")).thenReturn(Set.of(freePerk.id(), aysleMember.id(), hiddenPerk.id()));
        when(lookup.lists(CatalogArea.SPELL_LIST, alpha.id())).thenReturn(Set.of(aysleList.id()));
        read = AYSLE_ONLY;

        assertThat(relationships.values(aysleGroup, AYSLE_ONLY).get("perks")).isEqualTo(List.of(
                value(aysleMember.id(), "Ardor", true), value(freePerk.id(), "Zeal", true)));
        assertThat(relationships.values(aysleMember, AYSLE_ONLY).get("group")).isEqualTo(List.of(
                value(aysleGroup.id(), "Aysle Group", true)));
        assertThat(relationships.values(alpha, AYSLE_ONLY).get("lists")).isEqualTo(List.of(
                value(aysleList.id(), "Aysle Lore", true)));
    }

    @Test
    void unknownFieldsAndEmptyDeltasAreIgnored() {
        List<Issue> issues = new ArrayList<>();

        var relations = relationships.prepare(CatalogArea.SPELL_LIST, aysleList, Map.of(
                "name", new RelationDelta(Set.of(gamma.id()), null),
                "spells", new RelationDelta(null, null)), CHIEF, issues);

        assertThat(relations.memberships()).isEmpty();
        assertThat(relations.guards()).isEmpty();
        assertThat(issues).isEmpty();
    }

    @Test
    void listMembersChangeWithoutGuardsWhileListsOfAMemberAreGuarded() {
        List<Issue> issues = new ArrayList<>();

        var members = relationships.prepare(CatalogArea.SPELL_LIST, aysleList, Map.of(
                "spells", new RelationDelta(Set.of(gamma.id()), Set.of(alpha.id())),
                "unlockingPerks", new RelationDelta(Set.of(freePerk.id()), null)), AYSLE_ONLY, issues);

        assertThat(issues).isEmpty();
        assertThat(members.memberships()).containsEntry("spells", new Membership(List.of(gamma.id()), Set.of(alpha.id())))
                .containsEntry("unlockingPerks", new Membership(List.of(freePerk.id()), Set.of()));
        assertThat(members.guards()).isEmpty();

        var lists = relationships.prepare(CatalogArea.SPELL, null, Map.of(
                "lists", new RelationDelta(Set.of(aysleList.id()), null)), AYSLE_ONLY, issues);

        assertThat(issues).isEmpty();
        assertThat(lists.guards()).containsExactly(new Guard(CatalogArea.SPELL_LIST, aysleList.id(), REVISION));
    }

    @Test
    void contradictoryMissingForeignDuplicateAndNonMemberChangesAreReportedOncePerKind() {
        List<Issue> issues = new ArrayList<>();

        relationships.prepare(CatalogArea.SPELL_LIST, aysleList, Map.of("spells", new RelationDelta(
                Set.of(alpha.id(), unknown, hiddenSpell.id()), Set.of(alpha.id(), gamma.id()))), AYSLE_ONLY, issues);

        assertThat(issues).extracting(Issue::code)
                .containsExactlyInAnyOrder("conflicting", "duplicate", "unavailable", "not-member");
        assertThat(issues).allSatisfy(issue -> assertThat(issue.field()).isEqualTo("spells"));
        assertThat(issues).extracting(Issue::message).noneMatch(message -> message.contains(hiddenSpell.name()));
    }

    @Test
    void movingAPerkIntoAGroupRequiresAndGuardsItsPreviousGroup() {
        List<Issue> scoped = new ArrayList<>();

        var relations = relationships.prepare(CatalogArea.PERK_GROUP, aysleGroup, Map.of("perks",
                new RelationDelta(Set.of(freePerk.id(), tharkoldMember.id()), null)), AYSLE_ONLY, scoped);

        assertThat(scoped).extracting(Issue::code).containsExactly("unavailable");
        assertThat(relations.guards()).containsExactlyInAnyOrder(new Guard(CatalogArea.PERK, freePerk.id(), REVISION),
                new Guard(CatalogArea.PERK, tharkoldMember.id(), REVISION));

        List<Issue> chief = new ArrayList<>();
        var moved = relationships.prepare(CatalogArea.PERK_GROUP, aysleGroup, Map.of("perks",
                new RelationDelta(Set.of(tharkoldMember.id()), null)), CHIEF, chief);

        assertThat(chief).isEmpty();
        assertThat(moved.guards()).containsExactly(new Guard(CatalogArea.PERK, tharkoldMember.id(), REVISION),
                new Guard(CatalogArea.PERK_GROUP, tharkoldGroup.id(), REVISION));
    }

    @Test
    void aPreviousGroupThatNoLongerExistsBlocksTheMove() {
        existing.add(tharkoldMember2.id());
        when(lookup.groups("tharkold-group")).thenReturn(Set.of(id("deleted-group")));
        List<Issue> issues = new ArrayList<>();

        var relations = relationships.prepare(CatalogArea.PERK_GROUP, aysleGroup, Map.of("perks",
                new RelationDelta(Set.of(tharkoldMember2.id()), null)), CHIEF, issues);

        assertThat(issues).extracting(Issue::code).containsExactly("unavailable");
        assertThat(relations.guards()).containsExactly(new Guard(CatalogArea.PERK, tharkoldMember2.id(), REVISION));
    }

    @Test
    void aRemovalOnlyDeltaIsValidatedAndPassedOn() {
        when(lookup.lists(CatalogArea.SPELL_LIST, alpha.id())).thenReturn(Set.of(aysleList.id()));
        List<Issue> issues = new ArrayList<>();

        var relations = relationships.prepare(CatalogArea.SPELL, alpha, Map.of("lists",
                new RelationDelta(null, Set.of(aysleList.id()))), AYSLE_ONLY, issues);

        assertThat(issues).isEmpty();
        assertThat(relations.memberships()).containsEntry("lists", new Membership(List.of(), Set.of(aysleList.id())));
        assertThat(relations.guards()).containsExactly(new Guard(CatalogArea.SPELL_LIST, aysleList.id(), REVISION));
    }

    @Test
    void aPerkJoinsAtMostOneGroupAndLeavesItsCurrentGroupGuarded() {
        List<Issue> issues = new ArrayList<>();

        var join = relationships.prepare(CatalogArea.PERK, aysleMember, Map.of("group",
                new RelationDelta(Set.of(tharkoldGroup.id(), aysleGroup.id()), null)), CHIEF, issues);

        assertThat(issues).extracting(Issue::code).containsExactlyInAnyOrder("single", "duplicate");
        assertThat(join.guards()).containsExactlyInAnyOrder(
                new Guard(CatalogArea.PERK_GROUP, tharkoldGroup.id(), REVISION),
                new Guard(CatalogArea.PERK_GROUP, aysleGroup.id(), REVISION));

        List<Issue> moveIssues = new ArrayList<>();
        var move = relationships.prepare(CatalogArea.PERK, aysleMember, Map.of("group",
                new RelationDelta(Set.of(tharkoldGroup.id()), Set.of(aysleGroup.id()))), CHIEF, moveIssues);

        assertThat(moveIssues).isEmpty();
        assertThat(move.memberships().get("group")).isEqualTo(new Membership(List.of(tharkoldGroup.id()),
                Set.of(aysleGroup.id())));
        assertThat(move.guards()).containsExactly(new Guard(CatalogArea.PERK_GROUP, tharkoldGroup.id(), REVISION),
                new Guard(CatalogArea.PERK_GROUP, aysleGroup.id(), REVISION));
    }

    @Test
    void aPerkInAGroupOutsideTheScopeIsOfferedNoOtherGroup() {
        read = AYSLE_ONLY;

        var page = relationships.choices(prop(CatalogArea.PERK, "group"), tharkoldMember, choice(0, 10),
                AYSLE_ONLY, AYSLE_ONLY);

        assertThat(page.items()).isEmpty();
        assertThat(page.nextOffset()).isNull();
    }

    @Test
    void groupChoicesOfAnEditablePerkExcludeItsCurrentGroup() {
        var page = relationships.choices(prop(CatalogArea.PERK, "group"), aysleMember, choice(0, 10), CHIEF, CHIEF);

        assertThat(page.items()).containsExactly(new Summary("groups", tharkoldGroup.id(), "Tharkold Group"));
    }

    @Test
    void readableButNotEditableRecordsAreNotOfferedWhenWriteGrantsAreNarrower() {
        var narrowerThanChief = relationships.choices(prop(CatalogArea.SPELL_LIST, "spells"), null, choice(0, 10),
                AYSLE_ONLY, CHIEF);
        assertThat(narrowerThanChief.items()).extracting(Summary::name).containsExactly("Alpha", "Beta", "Gamma");

        EditorialScope.Grants both = new EditorialScope.Grants(false, Set.of(AYSLE, THARKOLD));
        read = both;
        var narrowerThanScope = relationships.choices(prop(CatalogArea.SPELL_LIST, "spells"), null, choice(0, 10),
                AYSLE_ONLY, both);
        assertThat(narrowerThanScope.items()).extracting(Summary::name).containsExactly("Alpha", "Beta", "Gamma");

        var sameScope = relationships.choices(prop(CatalogArea.SPELL_LIST, "spells"), aysleList, choice(0, 10),
                both, both);
        assertThat(sameScope.items()).extracting(Summary::name).containsExactly("Gamma");

        var chief = relationships.choices(prop(CatalogArea.SPELL_LIST, "spells"), null, choice(1, 2), CHIEF, CHIEF);
        assertThat(chief.items()).extracting(Summary::name).containsExactly("Beta", "Gamma");
        assertThat(chief.nextOffset()).isEqualTo(3);
    }

    @Test
    void perkChoicesSkipPerksWhosePreviousGroupIsNotEditableAndCheckEachGroupOnce() {
        read = AYSLE_ONLY;
        when(lookup.perkGroups(any())).thenReturn(Map.of(aysleMember.id(), "Aysle Group",
                tharkoldMember.id(), "tharkold-group", tharkoldMember2.id(), "tharkold-group"));

        var page = relationships.choices(prop(CatalogArea.PERK_GROUP, "perks"), aysleGroup, choice(0, 10),
                AYSLE_ONLY, AYSLE_ONLY);

        assertThat(page.items()).extracting(Summary::name).containsExactly("Ardor", "Zeal");
        verify(lookup, times(1)).groups("tharkold-group");
        verify(lookup).perkGroups(any());
    }

    @Test
    void perkChoicesForANewGroupTreatEveryGroupedPerkAsMoving() {
        when(lookup.perkGroups(any())).thenReturn(Map.of(aysleMember.id(), "Aysle Group",
                tharkoldMember.id(), "tharkold-group", tharkoldMember2.id(), "tharkold-group"));

        var page = relationships.choices(prop(CatalogArea.PERK_GROUP, "perks"), null, choice(0, 10), CHIEF, CHIEF);

        assertThat(page.items()).extracting(Summary::name)
                .containsExactly("Ardor", "Cyber Edge", "Cyber Reflex", "Hidden", "Zeal");
    }

    @Test
    void noPerkGroupLookupIsNeededWhenEveryHitIsAlreadyAMember() {
        when(lookup.groupMembers("aysle-group")).thenReturn(Set.of(freePerk.id(), aysleMember.id(),
                tharkoldMember.id(), tharkoldMember2.id(), hiddenPerk.id()));

        var page = relationships.choices(prop(CatalogArea.PERK_GROUP, "perks"), aysleGroup, choice(0, 10), CHIEF,
                CHIEF);

        assertThat(page.items()).isEmpty();
        verify(lookup, never()).perkGroups(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchingContinuesOverSourcePagesOnlyUntilTheRequestedPageAndItsSuccessorAreKnown() {
        RestrictedCatalogQuery<Spell> paged = mock(RestrictedCatalogQuery.class);
        when(paged.editorialSearch(eq("a"), eq(0), anyInt())).thenReturn(new EditorialPage(List.of(
                new EditorialSummary(alpha.id(), "Alpha")), 100));
        when(paged.editorialSearch(eq("a"), eq(100), anyInt())).thenReturn(new EditorialPage(List.of(
                new EditorialSummary(beta.id(), "Beta"), new EditorialSummary(gamma.id(), "Gamma")), 200));
        when(paged.editorialSearch(eq("a"), eq(200), anyInt())).thenReturn(new EditorialPage(List.of(), null));
        EditorialRelationships overPages = new EditorialRelationships(EditorialSources.builder(query(List.of()),
                permissions).restricted(CatalogArea.SPELL, paged).build(), lookup, revisions);
        Prop spells = prop(CatalogArea.SPELL_LIST, "spells");

        var first = overPages.choices(spells, null, new ChoiceQuery(Purpose.RELATIONSHIP, null, "spells", "a", 0, 1),
                CHIEF, CHIEF);
        assertThat(first.items()).extracting(Summary::name).containsExactly("Alpha");
        assertThat(first.nextOffset()).isEqualTo(1);
        verify(paged, never()).editorialSearch(eq("a"), eq(200), anyInt());

        var all = overPages.choices(spells, null, new ChoiceQuery(Purpose.RELATIONSHIP, null, "spells", "a", 0, 5),
                CHIEF, CHIEF);
        assertThat(all.items()).extracting(Summary::name).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(all.nextOffset()).isNull();
    }
}
