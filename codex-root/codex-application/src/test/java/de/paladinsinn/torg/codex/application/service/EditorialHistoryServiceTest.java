/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery.Kind;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort.RecordedChange;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.query;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.restricted;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The editors see the changes of an entry only while each shown state lies within their scope (ADR-025, ADR-066). */
class EditorialHistoryServiceTest {
    private static final String AYSLE = "sourcebook-aysle";
    private static final String THARKOLD = "sourcebook-tharkold";
    private static final long REVISION = 7L;
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());

    private final Spell alpha = spell("Alpha", Set.of(AYSLE), "SYN new text");
    private final Spell hidden = spell("Hidden", Set.of(THARKOLD), "SYN foreign");
    private final UUID list = id("list");
    private final EditorialHistoryPort history = mock(EditorialHistoryPort.class);
    private EditorialScope.Grants grants = CHIEF;
    private EditorialHistoryService service;

    @BeforeEach
    void setUp() {
        var sources = EditorialSources.builder(query(List.of()), () -> grants)
                .restricted(CatalogArea.SPELL, restricted(EntityType.SPELL, List.of(alpha, hidden), () -> grants))
                .restricted(CatalogArea.SPELL_LIST, restricted(EntityType.SPELL_LIST, List.of(list(List.of())),
                        () -> grants)).build();
        service = new EditorialHistoryService(sources, () -> grants, new EditorialRelationships(sources,
                mock(EditorialRelationshipLookup.class), mock(EditorialCatalogWritePort.class)), history);
    }

    private SpellList list(final List<UUID> spells) {
        return new SpellList(list, "SYN list", null, Set.of(AYSLE), Set.of(), Set.of(), spells, null, null, null, null);
    }

    private static EditorialScope.Grants editor(final String... publications) {
        return new EditorialScope.Grants(false, Set.of(publications));
    }

    private Spell former(final String product, final String text) {
        return new Spell(alpha.id(), "Alpha", null, Set.of(product), null, Map.of("alteration", 8), null, null, null, "",
                text, null);
    }

    private void recorded(final CatalogArea area, final UUID id, final Set<String> fields, final CatalogEntry before,
                          final CatalogEntry after) {
        when(history.change(area, id, REVISION)).thenReturn(Optional.of(new RecordedChange(
                before == null ? Kind.CREATED : Kind.CHANGED, true, fields, before, after)));
    }

    private List<Change> changes(final String area, final UUID id) {
        return service.changes(area, id, REVISION).changes();
    }

    private void assertNotFound(final String area, final UUID id) {
        assertThatThrownBy(() -> service.changes(area, id, REVISION)).isInstanceOfSatisfying(
                EditorialCatalogException.class, failure -> assertThat(failure.reason())
                        .isEqualTo(EditorialCatalogException.Reason.NOT_FOUND));
    }

    @Test
    void onlyTheFieldsWithAFlagShowWithTheLabelsOfTheEditor() {
        recorded(CatalogArea.SPELL, alpha.id(), Set.of("text", "requiredSkills", "duration", "slugSeed"),
                former(AYSLE, "SYN old text"), alpha);

        var read = service.changes("spells", alpha.id(), REVISION);

        assertThat(read.revision()).isEqualTo(REVISION);
        assertThat(read.kind()).isEqualTo(Kind.CHANGED);
        assertThat(read.previousKnown()).isTrue();
        assertThat(read.changes()).as("an empty text equals no text, and a data load is no change")
                .extracting(change -> change.field().label(), Change::before, Change::after).containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Required skills", List.of(Map.of("skill", "alteration",
                                "value", 8)), null),
                        org.assertj.core.groups.Tuple.tuple("Text", "SYN old text", "SYN new text"));
    }

    @Test
    void aCreationHasNoValueBefore() {
        recorded(CatalogArea.SPELL, alpha.id(), Set.of("name", "products", "text", "axiom"), null, alpha);

        assertThat(service.changes("spells", alpha.id(), REVISION).kind()).isEqualTo(Kind.CREATED);
        assertThat(changes("spells", alpha.id())).extracting(change -> change.field().key())
                .containsExactly("name", "publications", "text");
        assertThat(changes("spells", alpha.id())).extracting(Change::before).containsOnlyNulls();
    }

    @Test
    void theEditorNeedsTheScopeOfTheEntryAndOfBothStates() {
        recorded(CatalogArea.SPELL, alpha.id(), Set.of("products", "text"), former(THARKOLD, "SYN foreign text"), alpha);

        grants = editor(AYSLE);
        assertNotFound("spells", alpha.id());
        grants = editor(THARKOLD);
        assertNotFound("spells", alpha.id());
        grants = EditorialScope.Grants.NONE;
        assertNotFound("spells", alpha.id());
        grants = editor(AYSLE, THARKOLD);
        assertThat(changes("spells", alpha.id())).hasSize(2);
        grants = CHIEF;
        assertThat(changes("spells", alpha.id())).hasSize(2);
    }

    @Test
    void aFormerConditionOfAnotherPublicationNeedsItsScopeToo() {
        recorded(CatalogArea.SPELL, alpha.id(), Set.of("text"),
                former(AYSLE, "SYN <IF:" + THARKOLD + ">SYN gated</IF>"), alpha);

        grants = editor(AYSLE);
        assertNotFound("spells", alpha.id());
        grants = editor(AYSLE, THARKOLD);
        assertThat(changes("spells", alpha.id())).hasSize(1);
    }

    @Test
    void aChangeWithoutAnyStateOrAnUnknownRevisionIsNotFound() {
        recorded(CatalogArea.SPELL, alpha.id(), Set.of("text"), null, null);
        assertNotFound("spells", alpha.id());
        when(history.change(any(), any(), anyLong())).thenReturn(Optional.empty());
        assertNotFound("spells", alpha.id());
        assertNotFound("spells", id("missing"));
        assertNotFound("decks", alpha.id());
        assertNotFound("nothing", alpha.id());
    }

    @Test
    void theMembersOfAListShowOnlyWithinTheScope() {
        recorded(CatalogArea.SPELL_LIST, list, Set.of("spells"), list(List.of(hidden.id())),
                list(List.of(hidden.id(), alpha.id())));
        Map<String, Object> member = Map.of("id", alpha.id().toString(), "name", "Alpha", "editable", true);

        grants = editor(AYSLE);
        assertThat(changes("spell-lists", list)).singleElement().satisfies(change -> {
            assertThat(change.field().relationship()).isTrue();
            assertThat(change.before()).isNull();
            assertThat(change.after()).isEqualTo(List.of(member));
        });
        grants = CHIEF;
        assertThat(changes("spell-lists", list)).singleElement().satisfies(change ->
                assertThat((List<?>) change.after()).hasSize(2));

        recorded(CatalogArea.SPELL_LIST, list, Set.of("spells"), list(List.of()), list(List.of(hidden.id())));
        grants = editor(AYSLE);
        assertThat(changes("spell-lists", list)).as("only a hidden member changed").isEmpty();
    }

    @Test
    void theListOfTheRevisionsTellsWhichOnesTheEditorMayRead() {
        UUID actor = id("actor");
        var created = Instant.parse("2026-12-29T05:00:00Z");
        when(history.revisions(CatalogArea.SPELL, alpha.id(), 0, 10)).thenReturn(new EditorialHistoryPort.RevisionPage(
                List.of(new EditorialHistoryPort.Revision(REVISION, created, actor, Kind.CHANGED),
                        new EditorialHistoryPort.Revision(3L, created, null, Kind.CREATED)), 12));
        recorded(CatalogArea.SPELL, alpha.id(), Set.of("text"), former(AYSLE, "SYN"), alpha);
        when(history.change(CatalogArea.SPELL, alpha.id(), 3L)).thenReturn(Optional.of(new RecordedChange(Kind.CREATED,
                true, Set.of("text"), null, former(THARKOLD, "SYN foreign"))));

        grants = editor(AYSLE);
        var page = service.revisions("spells", alpha.id(), 0, 10);
        assertThat(page.total()).isEqualTo(12);
        assertThat(page.content()).containsExactly(
                new EditorialHistoryQuery.Revision(REVISION, created, actor, Kind.CHANGED, true),
                new EditorialHistoryQuery.Revision(3L, created, null, Kind.CREATED, false));

        grants = CHIEF;
        assertThat(service.revisions("spells", alpha.id(), 0, 10).content())
                .allMatch(EditorialHistoryQuery.Revision::readable);
        grants = editor(THARKOLD);
        assertThatThrownBy(() -> service.revisions("spells", alpha.id(), 0, 10))
                .isInstanceOf(EditorialCatalogException.class);
    }

    @ParameterizedTest
    @CsvSource({"-1, 10, page", "0, 0, size", "0, 101, size"})
    void aPageOutOfRangeIsInvalid(final int page, final int size, final String field) {
        assertThatThrownBy(() -> service.revisions("spells", alpha.id(), page, size)).isInstanceOfSatisfying(
                EditorialCatalogException.class, failure -> assertThat(failure.issues()).singleElement()
                        .satisfies(issue -> assertThat(issue.field()).isEqualTo(field)));
        verify(history, never()).revisions(any(), any(), org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    /** A new component without a descriptor would stay hidden; this test asks for a decision. */
    @ParameterizedTest
    @ValueSource(classes = {Cosm.class, Faction.class, Item.class, Miracle.class, MiracleList.class, Perk.class,
        PerkGroup.class, Power.class, PowerList.class, Publication.class, Race.class, Shard.class, Spell.class,
        SpellList.class, Tag.class, Threat.class, Vehicle.class})
    void everyComponentOfAnEntryHasADescriptor(final Class<? extends CatalogEntry> type) {
        CatalogArea area = Arrays.stream(CatalogArea.values()).filter(candidate -> type.getSimpleName()
                .equalsIgnoreCase(candidate.name().replace("_", ""))).findFirst().orElseThrow();
        Set<String> keys = EditorialFields.fields(area, false, true).stream()
                .map(de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field::key)
                .collect(java.util.stream.Collectors.toSet());

        assertThat(Arrays.stream(type.getRecordComponents()).map(java.lang.reflect.RecordComponent::getName)
                .filter(name -> !Set.of("id", "slugSeed").contains(name))
                .map(name -> EditorialHistoryService.KEYS.getOrDefault(name, name))).allMatch(keys::contains);
    }
}
