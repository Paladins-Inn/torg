/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FactionServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final OffsetDateTime EARLIER = NOW.minusDays(10);
    private static final OperativeCaller ORGA = new OperativeCaller("test-orga", Set.of("ORGA"), ServiceFixtures.ORGA_ID);
    private static final OperativeCaller ADMIN = new OperativeCaller("test-admin", Set.of("ADMIN"), ServiceFixtures.ADMIN_ID);
    private static final UUID THARKOLD = UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff");
    private static final String UUID_SHAPED_SLUG = "a3f1b2c4-0000-4000-8000-000000000001";

    /** Texts as the English bundle has them: "Created faction", "Modified faction", "Deleted faction". */
    private static final HistoryTextPort TEXTS = (key, arguments) -> arguments.length == 0
            ? key.substring(key.lastIndexOf('.') + 1)
            : capitalized(key.substring(key.lastIndexOf('.') + 1)) + " " + arguments[0];

    @Mock
    private FactionPersistencePort persistence;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("syn-faction");
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth", "tharkold", "universal");
        }

        @Override
        public Map<String, UUID> cosmIds() {
            return Map.of("core-earth", Faction.DEFAULT_COSM_ID, "tharkold", THARKOLD);
        }
    };

    private ArbitrationFixtures.RecordingEvents events;
    private FactionService service;

    @BeforeEach
    void setUp() {
        events = new ArbitrationFixtures.RecordingEvents(
                new HistoryRecorder(historyPersistence, historyPersistence::append, TEXTS, CLOCK));
        service = new FactionService(persistence, new FactionNamingPolicy(), catalog, events, CLOCK);
    }

    static Stream<OperativeCaller> unprivilegedCallers() {
        return Stream.of(OperativeCaller.anonymous(),
                new OperativeCaller("test-player", Set.of("PLAYER")),
                new OperativeCaller("test-handler", Set.of("HANDLER")),
                new OperativeCaller("test-judge", Set.of("JUDGE")));
    }

    @Test
    void requiresAllCollaborators() {
        FactionNamingPolicy policy = new FactionNamingPolicy();

        assertThatNullPointerException().isThrownBy(() -> new FactionService(null, policy, catalog, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionService(persistence, null, catalog, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionService(persistence, policy, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionService(persistence, policy, catalog, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionService(persistence, policy, catalog, events, null));
    }

    @Test
    void theFactionOwnsItsHistoryAndNobodyControlsIt() {
        Faction faction = stored("syn-faction");

        assertThat(HistoryOwner.of(faction)).isEqualTo(new HistoryOwner(HistoryOwnerType.FACTION, faction.getId(), null));
    }

    // ---- reading ----

    @Test
    void readsActiveFactionsByIdAndBySlug() {
        Faction active = stored("syn-faction");
        when(persistence.findById(active.getId())).thenReturn(Optional.of(active));
        when(persistence.findBySlug("syn-faction")).thenReturn(Optional.of(active));

        assertThat(service.findById(active.getId())).contains(active);
        assertThat(service.findBySlug("syn-faction")).contains(active);
    }

    @Test
    void deletedAndUnknownFactionsAreNotFound() {
        Faction deleted = stored("syn-deleted").delete(CLOCK);
        UUID unknown = UUID.randomUUID();
        when(persistence.findById(deleted.getId())).thenReturn(Optional.of(deleted));
        when(persistence.findBySlug("syn-deleted")).thenReturn(Optional.of(deleted));
        when(persistence.findById(unknown)).thenReturn(Optional.empty());
        when(persistence.findBySlug("syn-unknown")).thenReturn(Optional.empty());

        assertThat(service.findById(deleted.getId())).isEmpty();
        assertThat(service.findBySlug("syn-deleted")).isEmpty();
        assertThat(service.findById(unknown)).isEmpty();
        assertThat(service.findBySlug("syn-unknown")).isEmpty();
    }

    @Test
    void listsThePageOfTheActiveFactions() {
        Page<Faction> page = new Page<>(List.of(stored("syn-a")), 0, 20, 1);
        when(persistence.findAllActive(new PageRequest(0, 20))).thenReturn(page);

        assertThat(service.list(new PageRequest(0, 20))).isSameAs(page);
    }

    // ---- create ----

    @Test
    void createStoresANewFactionWithTheDefaultEntry() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Faction submitted = Faction.builder()
                .id(UUID.randomUUID()).slug("syn-faction").name("SYN Faction").description("Synthetic faction.")
                .cosm("tharkold").cosmId(UUID.randomUUID()).systemName("  SYN System ")
                .created(EARLIER).deleted(EARLIER)
                .build();

        Faction created = service.create(submitted, ORGA);

        assertThat(created.getId()).isNotNull().isNotEqualTo(submitted.getId());
        assertThat(created.getSlug()).isEqualTo("syn-faction");
        assertThat(created.getName()).isEqualTo("SYN Faction");
        assertThat(created.getDescription()).isEqualTo("Synthetic faction.");
        assertThat(created.getCosm()).isEqualTo("tharkold");
        assertThat(created.getCosmId()).isEqualTo(THARKOLD);
        assertThat(created.getSystemName()).isEqualTo("  SYN System ");
        assertThat(created.getCreated()).isEqualTo(NOW);
        assertThat(created.isDeleted()).isFalse();
        HistoryEntry entry = savedEntry(created);
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.FACTION);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(ServiceFixtures.ORGA_ID);
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.getData()).isEqualTo("Created faction");
    }

    @Test
    void createUsesTheTextOfTheUserForTheEntry() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction created = service.create(submitted("syn-faction", "SYN Faction"), "  Founded for tests.  ", ADMIN);

        assertThat(savedEntry(created).getData()).isEqualTo("Founded for tests.");
        assertThat(savedEntry(created).getCreator()).isEqualTo(ServiceFixtures.ADMIN_ID);
    }

    @ParameterizedTest
    @MethodSource("unprivilegedCallers")
    void onlyOrgaAndAdminCreateFactions(final OperativeCaller caller) {
        Faction submitted = submitted("syn-faction", "SYN Faction");

        assertThatThrownBy(() -> service.create(submitted, caller)).isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(persistence, historyPersistence);
    }

    @Test
    void createRejectsInvalidData() {
        Faction submitted = submitted(UUID_SHAPED_SLUG, " ").toBuilder().cosm("Bad Cosm").build();
        String tooLong = "x".repeat(HistoryEntry.MAX_DATA_LENGTH + 1);

        assertThatThrownBy(() -> service.create(submitted, tooLong, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                                .containsExactly(tuple("slug", Violation.PATTERN), tuple("name", Violation.REQUIRED),
                                        tuple("cosm", Violation.SLUG), tuple("cosm", Violation.UNKNOWN_COSM),
                                        tuple("historyEntry", Violation.LENGTH)));
        verify(persistence, never()).save(any());
    }

    @Test
    void createRejectsAnUnknownOrMissingCosm() {
        assertThatThrownBy(() -> service.create(submitted("syn-faction", "SYN Faction").toBuilder()
                .cosm("atlantis").build(), ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                                .containsExactly(tuple("cosm", Violation.UNKNOWN_COSM)));
        // a cosm of the Torg Codex without an ID in the catalog is no cosm of a faction
        assertThatThrownBy(() -> service.create(submitted("syn-faction", "SYN Faction").toBuilder()
                .cosm("universal").build(), ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                                .containsExactly(tuple("cosm", Violation.UNKNOWN_COSM)));
        verify(persistence, never()).save(any());
    }

    @Test
    void aMissingCosmIsTheDefaultCosmWithItsCodexId() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        for (String missing : new String[] {null, "", "  "}) {
            Faction created = service.create(submitted("syn-faction", "SYN Faction").toBuilder().cosm(missing)
                    .build(), ORGA);

            assertThat(created.getCosm()).as("cosm '%s'", missing).isEqualTo("core-earth");
            assertThat(created.getCosmId()).isEqualTo(Faction.DEFAULT_COSM_ID);
        }
    }

    @Test
    void createRejectsSlugsThatBreakTheRule() {
        for (String slug : List.of("1abc", "A-b", "a", "-x", "a" + "b".repeat(63))) {
            assertThatThrownBy(() -> service.create(submitted(slug, "SYN Faction"), ORGA))
                    .as(slug).isInstanceOf(InvalidFactionException.class);
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void createRejectsATakenSlugEvenOfADeletedFaction() {
        when(persistence.slugExists("syn-deleted")).thenReturn(true);

        assertThatThrownBy(() -> service.create(submitted("syn-deleted", "SYN Faction"), ORGA))
                .isInstanceOfSatisfying(FactionSlugTakenException.class, exception ->
                        assertThat(exception.getSlug()).isEqualTo("syn-deleted"));
        verify(persistence, never()).save(any());
    }

    // ---- update ----

    @Test
    void updateChangesNameAndDescriptionButNeverTheSlug() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction updated = service.update(stored.getId(), "SYN Renamed", "New text.", "New System", null, ORGA);

        assertThat(updated.getId()).isEqualTo(stored.getId());
        assertThat(updated.getSlug()).isEqualTo("syn-faction");
        assertThat(updated.getName()).isEqualTo("SYN Renamed");
        assertThat(updated.getDescription()).isEqualTo("New text.");
        assertThat(updated.getSystemName()).isEqualTo("New System");
        assertThat(updated.getCosm()).as("the cosm never changes").isEqualTo("tharkold");
        assertThat(updated.getCreated()).isEqualTo(EARLIER);
        assertThat(updated.getModified()).isEqualTo(NOW);
        assertThat(savedEntry(updated).getData()).isEqualTo("Modified faction");
    }

    @Test
    void updateBySlugResolvesTheFactionByItsSlug() {
        Faction stored = stored("syn-faction");
        when(persistence.findBySlug("syn-faction")).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction updated = service.updateBySlug("syn-faction", "SYN Renamed", null, null, "Renamed for tests.", ADMIN);

        assertThat(updated.getId()).isEqualTo(stored.getId());
        assertThat(updated.getSlug()).isEqualTo("syn-faction");
        assertThat(updated.getDescription()).isNull();
        assertThat(savedEntry(updated).getData()).isEqualTo("Renamed for tests.");
    }

    @Test
    void updateOfADeletedOrUnknownFactionIsNotFound() {
        Faction deleted = stored("syn-deleted").delete(CLOCK);
        UUID unknown = UUID.randomUUID();
        when(persistence.findById(deleted.getId())).thenReturn(Optional.of(deleted));
        when(persistence.findById(unknown)).thenReturn(Optional.empty());
        when(persistence.findBySlug("syn-deleted")).thenReturn(Optional.of(deleted));
        when(persistence.findBySlug("syn-unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(deleted.getId(), "X", null, null, null, ORGA))
                .isInstanceOfSatisfying(FactionNotFoundException.class, exception ->
                        assertThat(exception.getReference()).isEqualTo(deleted.getId().toString()));
        assertThatThrownBy(() -> service.update(unknown, "X", null, null, null, ORGA))
                .isInstanceOf(FactionNotFoundException.class);
        assertThatThrownBy(() -> service.updateBySlug("syn-deleted", "X", null, null, null, ORGA))
                .isInstanceOfSatisfying(FactionNotFoundException.class, exception ->
                        assertThat(exception.getReference()).isEqualTo("syn-deleted"));
        assertThatThrownBy(() -> service.updateBySlug("syn-unknown", "X", null, null, null, ORGA))
                .isInstanceOf(FactionNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @ParameterizedTest
    @MethodSource("unprivilegedCallers")
    void onlyOrgaAndAdminUpdateFactions(final OperativeCaller caller) {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> service.update(id, "X", null, null, null, caller))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.updateBySlug("syn-faction", "X", null, null, null, caller))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(persistence, historyPersistence);
    }

    @Test
    void updateRejectsInvalidData() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        String tooLong = "x".repeat(HistoryEntry.MAX_DATA_LENGTH + 1);

        assertThatThrownBy(() -> service.update(stored.getId(), null, "D".repeat(5001), "S".repeat(101), tooLong, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field)
                                .containsExactly("name", "systemName", "description", "historyEntry"));
        verify(persistence, never()).save(any());
    }

    // ---- delete ----

    @Test
    void deleteSoftDeletesTheFactionAndWritesTheEntry() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.countActiveOperatives("syn-faction")).thenReturn(0L);
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(stored.getId(), ORGA);

        ArgumentCaptor<Faction> faction = ArgumentCaptor.forClass(Faction.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(faction.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(faction.getValue().getId()).isEqualTo(stored.getId());
        assertThat(faction.getValue().getSlug()).isEqualTo("syn-faction");
        assertThat(faction.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted faction");
        assertThat(entry.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.FACTION);
        assertThat(entry.getValue().getOwnerId()).isEqualTo(stored.getId());
        assertThat(entry.getValue().getCreator()).isEqualTo(ServiceFixtures.ORGA_ID);
    }

    @Test
    void deleteBySlugResolvesTheFactionByItsSlug() {
        Faction stored = stored("syn-faction");
        when(persistence.findBySlug("syn-faction")).thenReturn(Optional.of(stored));
        when(persistence.countActiveOperatives("syn-faction")).thenReturn(0L);
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.deleteBySlug("syn-faction", ADMIN);

        ArgumentCaptor<Faction> faction = ArgumentCaptor.forClass(Faction.class);
        verify(persistence).save(faction.capture());
        assertThat(faction.getValue().isDeleted()).isTrue();
    }

    @Test
    void deleteOfAFactionWithActiveOperativesIsRefused() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.countActiveOperatives("syn-faction")).thenReturn(2L);

        assertThatThrownBy(() -> service.delete(stored.getId(), ORGA))
                .isInstanceOfSatisfying(FactionInUseException.class, exception -> {
                    assertThat(exception.getSlug()).isEqualTo("syn-faction");
                    assertThat(exception.getOperatives()).isEqualTo(2L);
                });
        verify(persistence, never()).save(any());
    }

    @Test
    void deleteOfADeletedOrUnknownFactionIsNotFound() {
        Faction deleted = stored("syn-deleted").delete(CLOCK);
        when(persistence.findById(deleted.getId())).thenReturn(Optional.of(deleted));
        when(persistence.findBySlug("syn-unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(deleted.getId(), ORGA)).isInstanceOf(FactionNotFoundException.class);
        assertThatThrownBy(() -> service.deleteBySlug("syn-unknown", ORGA))
                .isInstanceOf(FactionNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @ParameterizedTest
    @MethodSource("unprivilegedCallers")
    void onlyOrgaAndAdminDeleteFactions(final OperativeCaller caller) {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> service.delete(id, caller)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.deleteBySlug("syn-faction", caller))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(persistence, historyPersistence);
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEvent() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction created = service.create(submitted("syn-faction", "SYN Faction"), " SYN text ", ADMIN);

        FactionEvent event = EventAsserts.assertEvent(events.single(FactionEvent.class), DcisChange.CREATED,
                ServiceFixtures.ADMIN_ID, " SYN text ",
                HistoryEntries.change(HistoryOwner.of(created), HistoryAction.CREATED));
        assertThat(event.faction()).isEqualTo(created);
        assertThat(savedEntry(created).getData()).isEqualTo("SYN text");
    }

    @Test
    void updateAndUpdateBySlugPublishUpdatedEvents() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.findBySlug("syn-faction")).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction byId = service.update(stored.getId(), "SYN Renamed", null, null, null, ORGA);
        Faction bySlug = service.updateBySlug("syn-faction", "SYN Again", null, null, "SYN text", ADMIN);

        assertThat(events.history(FactionEvent.class)).hasSize(2);
        FactionEvent first = EventAsserts.assertEvent(events.history(FactionEvent.class).get(0),
                DcisChange.UPDATED, ServiceFixtures.ORGA_ID, null,
                HistoryEntries.change(HistoryOwner.of(byId), HistoryAction.MODIFIED));
        assertThat(first.faction()).isEqualTo(byId);
        FactionEvent second = EventAsserts.assertEvent(events.history(FactionEvent.class).get(1),
                DcisChange.UPDATED, ServiceFixtures.ADMIN_ID, "SYN text",
                HistoryEntries.change(HistoryOwner.of(bySlug), HistoryAction.MODIFIED));
        assertThat(second.faction()).isEqualTo(bySlug);
    }

    @Test
    void deleteAndDeleteBySlugPublishDeletedEvents() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.findBySlug("syn-faction")).thenReturn(Optional.of(stored));
        when(persistence.countActiveOperatives("syn-faction")).thenReturn(0L);
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(stored.getId(), ORGA);
        service.deleteBySlug("syn-faction", ADMIN);

        assertThat(events.history(FactionEvent.class)).hasSize(2);
        FactionEvent first = EventAsserts.assertEvent(events.history(FactionEvent.class).get(0),
                DcisChange.DELETED, ServiceFixtures.ORGA_ID, null,
                HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.DELETED));
        assertThat(first.faction().isDeleted()).isTrue();
        EventAsserts.assertEvent(events.history(FactionEvent.class).get(1), DcisChange.DELETED,
                ServiceFixtures.ADMIN_ID, null, HistoryEntries.change(HistoryOwner.of(stored),
                        HistoryAction.DELETED));
    }

    @Test
    void aRefusedUseCasePublishesNoEvent() {
        Faction stored = stored("syn-faction");
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.countActiveOperatives("syn-faction")).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(stored.getId(), ORGA)).isInstanceOf(FactionInUseException.class);

        assertThat(events.all).isEmpty();
    }

    // ---- helpers ----

    private HistoryEntry savedEntry(final Faction faction) {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(faction);
        verify(historyPersistence).append(entry.capture());
        return entry.getValue();
    }

    private static Faction submitted(final String slug, final String name) {
        return Faction.builder().slug(slug).name(name).cosm("core-earth").cosmId(Faction.DEFAULT_COSM_ID).build();
    }

    private static Faction stored(final String slug) {
        return Faction.builder()
                .id(UUID.randomUUID()).slug(slug).name("SYN Faction").description("Synthetic faction.")
                .cosm("tharkold").cosmId(THARKOLD)
                .created(EARLIER).modified(EARLIER)
                .build();
    }

    private static String capitalized(final String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
