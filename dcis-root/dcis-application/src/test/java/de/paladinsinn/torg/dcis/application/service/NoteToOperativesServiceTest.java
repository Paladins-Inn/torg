/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidNoteToOperativesException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperativesPolicy;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesShown;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.LATER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.UNKNOWN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.operative;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Roles, tenants (ADR-043), publication, the internal note, and history entries (ADR-053) of the use cases of notes to
 * operatives.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NoteToOperativesServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);
    private static final UUID PLAYER_C_ID = UUID.fromString("00000000-0000-4000-8000-000000000b03");
    private static final OperativeCaller PLAYER_C = new OperativeCaller("test-player-c", Set.of("PLAYER"), PLAYER_C_ID);

    @Mock
    private NoteToOperativesPersistencePort persistence;
    @Mock
    private ReportPersistencePort reports;
    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private OperativePortraitPort images;
    @Mock
    private ImageReferencePort references;
    private TitleImages titleImages;

    private final Map<UUID, NoteToOperatives> noteStore = new HashMap<>();
    private final Map<UUID, Operative> operativeStore = new HashMap<>();

    private ArbitrationFixtures.RecordingEvents events;
    private NoteToOperativesService service;

    @BeforeEach
    void setUp() {
        events = ServiceFixtures.events(historyPersistence);
        titleImages = new TitleImages(images, references);
        service = new NoteToOperativesService(persistence, reports, operatives, CATALOG, new NoteToOperativesPolicy(),
                events, CLOCK, titleImages, () -> Campaign.START);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(noteStore.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(operatives.findByOwner(any(UUID.class))).thenAnswer(call -> operativeStore.values().stream()
                .filter(found -> call.getArgument(0).equals(found.getOwner())).toList());

        known(operative(PLAYER_A_ID, ALPHA));
        known(operative(PLAYER_B_ID, BETA));
        known(operative(PLAYER_C_ID, ALPHA).retire(CLOCK));
    }

    @Test
    void requiresAllCollaborators() {
        NoteToOperativesPolicy policy = new NoteToOperativesPolicy();

        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                null, reports, operatives, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, null, operatives, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, reports, null, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, reports, operatives, null, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, reports, operatives, CATALOG, null, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, reports, operatives, CATALOG, policy, null, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, reports, operatives, CATALOG, policy, events, null, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new NoteToOperativesService(
                persistence, reports, operatives, CATALOG, policy, events, CLOCK, null, () -> Campaign.START));
    }

    // ---- reading ----

    @Test
    void aPublishedNoteIsVisibleToManagersHandlersOfItsFactionsAndCommanders() {
        NoteToOperatives note = stored(note(EARLIER, ALPHA));

        assertThat(internalNoteSeenBy(note, ORGA)).isEqualTo("SYN internal");
        assertThat(internalNoteSeenBy(note, JUDGE)).isEqualTo("SYN internal");
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, PLAYER_A)).get()
                .extracting(NoteToOperatives::getInternalNote).isNull();
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, COMMANDER)).get()
                .extracting(NoteToOperatives::getInternalNote).isNull();
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, PLAYER_B)).isEmpty();
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, PLAYER_C)).isEmpty();
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, ANONYMOUS)).isEmpty();
    }

    @Test
    void beforeItsPublishDateOnlyManagersSeeANote() {
        NoteToOperatives note = stored(note(LATER, ALPHA));

        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, PLAYER_A)).isEmpty();
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, COMMANDER)).isEmpty();
        assertThat(service.findByIdForRequest(note.getId(), ALPHA, false, JUDGE)).isPresent();
    }

    @Test
    void aNoteIsOnlyFoundInItsAssignedAndKnownFactions() {
        NoteToOperatives note = stored(note(EARLIER, ALPHA));
        NoteToOperatives lost = stored(note(EARLIER, UNKNOWN));

        assertThat(service.findByIdForRequest(note.getId(), BETA, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(note.getId(), null, false, ADMIN)).isPresent();
        assertThat(service.findByIdForRequest(lost.getId(), UNKNOWN, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(UUID.randomUUID(), ALPHA, false, ADMIN)).isEmpty();
    }

    @Test
    void deletedNotesAreShownOnRequestToManagersOnly() {
        NoteToOperatives deleted = stored(note(EARLIER, ALPHA).delete(CLOCK));

        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, false, ORGA)).isEmpty();
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, true, ORGA)).isPresent();
        assertThatThrownBy(() -> service.findByIdForRequest(deleted.getId(), ALPHA, true, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void managersSearchAllNotesOthersOnlyPublishedOnesWithoutInternalNote() {
        NoteToOperatives note = note(EARLIER, ALPHA);
        Page<NoteToOperatives> page = new Page<>(List.of(note), 0, 20, 1);
        when(persistence.search(any(), any(), any(), any())).thenReturn(page);

        assertThat(service.search(ALPHA, NoteToOperativesFilter.all(), PAGE, JUDGE).content())
                .extracting(NoteToOperatives::getInternalNote).containsExactly("SYN internal");
        verify(persistence).search(ALPHA, NoteToOperativesFilter.all(), null, PAGE);
        assertThat(service.search(ALPHA, NoteToOperativesFilter.all(), PAGE, PLAYER_A).content())
                .extracting(NoteToOperatives::getInternalNote).containsOnlyNulls();
        assertThat(service.search(BETA, NoteToOperativesFilter.all(), PAGE, COMMANDER).content()).hasSize(1);
        verify(persistence).search(ALPHA, NoteToOperativesFilter.all(), NOW, PAGE);
        verify(persistence).search(BETA, NoteToOperativesFilter.all(), NOW, PAGE);
    }

    @Test
    void searchIsDeniedToCallersWithoutOperativeOfTheFaction() {
        assertThatThrownBy(() -> service.search(UNKNOWN, NoteToOperativesFilter.all(), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.search(ALPHA, new NoteToOperativesFilter("syn", true), PAGE, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(ALPHA, NoteToOperativesFilter.all(), PAGE, PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(ALPHA, NoteToOperativesFilter.all(), PAGE, PLAYER_C))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(ALPHA, NoteToOperativesFilter.all(), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).search(any(), any(), any(), any());
    }

    @Test
    void theReportsOfANoteAreListedForItsReaders() {
        NoteToOperatives note = stored(note(EARLIER, ALPHA));
        Page<Report> page = new Page<>(List.of(), 0, 20, 0);
        when(reports.findByNote(any(), anyBoolean(), any(), any())).thenReturn(page);

        assertThat(service.reportsOfNote(note.getId(), ALPHA, true, PAGE, ORGA)).isSameAs(page);
        verify(reports).findByNote(note.getId(), true, null, PAGE);
        assertThat(service.reportsOfNote(note.getId(), ALPHA, false, PAGE, PLAYER_A)).isEqualTo(page);
        verify(reports).findByNote(note.getId(), false, PLAYER_A_ID, PAGE);
        // a commander may ask for the own deleted reports (exception of ADR-007); the query restricts them
        assertThat(service.reportsOfNote(note.getId(), ALPHA, true, PAGE, PLAYER_A)).isEqualTo(page);
        verify(reports).findByNote(note.getId(), true, PLAYER_A_ID, PAGE);
        assertThatThrownBy(() -> service.reportsOfNote(note.getId(), ALPHA, false, PAGE, PLAYER_B))
                .isInstanceOf(NoteToOperativesNotFoundException.class).hasMessageContaining(note.getId().toString());
    }

    @Test
    void aCommanderListsTheOwnDeletedReportsOfANoteInTheNarrowView() {
        NoteToOperatives note = stored(note(EARLIER, ALPHA));
        Report active = Report.builder().id(UUID.randomUUID()).name("SYN Active").commander(PLAYER_A_ID)
                .faction(ALPHA).note(note.getId()).success(OutcomeLevel.GOOD)
                .member(OperativeReportDebrief.tentative(UUID.randomUUID())).build();
        Report deleted = active.toBuilder().id(UUID.randomUUID()).name("SYN Deleted").deleted(NOW).build();
        when(reports.findByNote(any(), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(active, deleted), 0, 20, 2));

        List<Report> listed = service.reportsOfNote(note.getId(), ALPHA, true, PAGE, PLAYER_A).content();

        assertThat(listed.getFirst()).usingRecursiveComparison().isEqualTo(active);
        assertThat(listed.get(1).getName()).isEqualTo("SYN Deleted");
        assertThat(listed.get(1).getDeleted()).isEqualTo(NOW);
        assertThat(listed.get(1).getTeam()).isEmpty();
        assertThat(listed.get(1).getNote()).isNull();
        assertThat(service.reportsOfNote(note.getId(), ALPHA, true, PAGE, ORGA).content().get(1).getTeam())
                .hasSize(1);
    }

    @Test
    void aNewNoteIsPublishedAndStartsNow() {
        NoteToOperatives withFaction = service.newNote(ALPHA);
        NoteToOperatives without = service.newNote(null);

        assertThat(withFaction.getPublishDate()).isEqualTo(NOW);
        assertThat(withFaction.getStart()).isEqualTo(NOW);
        assertThat(withFaction.getPeriod()).isEqualTo(NoteToOperatives.DEFAULT_PERIOD);
        assertThat(withFaction.getFactions()).containsExactly(ALPHA);
        assertThat(without.getFactions()).isEmpty();
    }

    // ---- create ----

    @Test
    void orgaAndAdminCreateNotes() {
        NoteToOperatives created = service.create(note(EARLIER, ALPHA, BETA), null, ORGA);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getCreated()).isEqualTo(NOW);
        assertThat(created.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.NOTE_TO_OPERATIVE);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(ORGA_ID);
        assertThat(entry.getData()).isEqualTo("Created note to operatives");
    }

    @Test
    void judgesCommandersAndPlayersCreateNoNotes() {
        for (OperativeCaller caller : List.of(JUDGE, COMMANDER, PLAYER_A, ANONYMOUS)) {
            assertThatThrownBy(() -> service.create(note(EARLIER, ALPHA), null, caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        verifyNoInteractions(persistence, historyPersistence);
    }

    @Test
    void createRejectsInvalidDataUnknownFactionsAndLongEntries() {
        NoteToOperatives invalid = note(EARLIER, "syn-zeta", "syn-gamma", ALPHA).toBuilder().name(" ").build();

        assertThatThrownBy(() -> service.create(invalid, ServiceFixtures.tooLongEntry(), ADMIN))
                .isInstanceOfSatisfying(InvalidNoteToOperativesException.class, exception -> {
                    assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                            .containsExactly(tuple("name", Violation.REQUIRED),
                                    tuple("factions", Violation.UNKNOWN_FACTION),
                                    tuple("factions", Violation.UNKNOWN_FACTION),
                                    tuple("historyEntry", Violation.LENGTH));
                    assertThat(exception.violationCodes().get(1).args()).containsExactly("syn-gamma");
                    assertThat(exception.getViolations()).hasSize(4);
                });
        verify(persistence, never()).save(any());
    }

    // ---- update and assignment ----

    @Test
    void updateReplacesDetailsAndFactions() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));
        NoteToOperatives changes = note(NOW, BETA).toBuilder().version(stored.getVersion()).name("SYN Renamed")
                .internalNote(null).build();

        NoteToOperatives updated = service.update(ALPHA, stored.getId(), changes, shown(stored), null, ADMIN);

        assertThat(updated.getId()).isEqualTo(stored.getId());
        assertThat(updated.getName()).isEqualTo("SYN Renamed");
        assertThat(updated.getPublishDate()).isEqualTo(NOW);
        assertThat(updated.getInternalNote()).isNull();
        assertThat(updated.getFactions()).containsExactly(BETA);
        assertThat(savedEntry().getData()).isEqualTo("Modified note to operatives");
    }

    /** The version of the change has no effect, and a faction that somebody else removed does not come back. */
    @Test
    void theLastSaveWinsAndOnlyChangedFactionsCount() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));
        NoteToOperatives changes = note(EARLIER, ALPHA).toBuilder().version(stored.getVersion() + 1).name("SYN Later")
                .faction(BETA).build();

        NoteToOperatives updated = service.update(ALPHA, stored.getId(), changes,
                new NoteToOperativesShown(EARLIER, Set.of(ALPHA, BETA)), null, ORGA);

        assertThat(updated.getName()).isEqualTo("SYN Later");
        assertThat(updated.getFactions()).containsExactly(ALPHA);
    }

    @Test
    void updateWithoutVersionUsesTheTextOfTheEditor() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));

        service.update(null, stored.getId(), note(EARLIER, ALPHA).toBuilder().version(null).build(), shown(stored),
                "  Clarified.  ", ORGA);

        assertThat(savedEntry().getData()).isEqualTo("Clarified.");
    }

    @Test
    void updateDetectsAnotherPublishDateInvalidDataForeignEditorsAndMissingNotes() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));
        NoteToOperatives deleted = stored(note(EARLIER, ALPHA).delete(CLOCK));
        NoteToOperatives outdated = note(EARLIER, ALPHA).toBuilder().version(stored.getVersion() + 1).build();

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), outdated,
                new NoteToOperativesShown(LATER, Set.of(ALPHA)), null, ORGA))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, exception -> {
                    assertThat(exception.getType()).isEqualTo(HistoryOwnerType.NOTE_TO_OPERATIVE);
                    assertThat(exception.getId()).isEqualTo(stored.getId());
                });
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), outdated,
                new NoteToOperativesShown(null, Set.of(ALPHA)), null, ORGA))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), note(null, ALPHA), shown(stored), null, ORGA))
                .isInstanceOfSatisfying(InvalidNoteToOperativesException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field)
                                .containsExactly("publishDate", "start"));
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), outdated, shown(stored), null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(ALPHA, deleted.getId(), outdated, shown(deleted), null, ORGA))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
        assertThatThrownBy(() -> service.update(BETA, stored.getId(), outdated, shown(stored), null, ORGA))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void orgaAndAdminAddFactionsToANote() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));

        NoteToOperatives assigned = service.assignFactions(ALPHA, stored.getId(), Set.of(BETA), ADMIN);

        assertThat(assigned.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(savedEntry().getData()).isEqualTo("Modified note to operatives");
        assertThatThrownBy(() -> service.assignFactions(ALPHA, stored.getId(), Set.of(BETA), JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.assignFactions(ALPHA, stored.getId(), Set.of(UNKNOWN), ORGA))
                .isInstanceOf(InvalidNoteToOperativesException.class);
        assertThatThrownBy(() -> service.assignFactions(BETA, stored.getId(), Set.of(BETA), ORGA))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
    }

    // ---- delete and restore ----

    @Test
    void orgaDeletesAndAdminRestoresANote() {
        NoteToOperatives active = stored(note(EARLIER, ALPHA));

        service.delete(ALPHA, active.getId(), ORGA);

        ArgumentCaptor<NoteToOperatives> note = ArgumentCaptor.forClass(NoteToOperatives.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(note.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(note.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted note to operatives");

        stored(note.getValue());
        assertThat(service.restore(ALPHA, active.getId(), ADMIN).isDeleted()).isFalse();
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, times(2)).save(any());
        verify(historyPersistence, times(2)).append(entries.capture());
        assertThat(entries.getAllValues().getLast().getData()).isEqualTo("Restored note to operatives");
        assertThat(entries.getAllValues().getLast().getCreator()).isEqualTo(ADMIN_ID);
    }

    @Test
    void deleteAndRestoreDoNothingTwiceAndDenyOtherUsers() {
        NoteToOperatives active = stored(note(EARLIER, ALPHA));
        NoteToOperatives deleted = stored(note(EARLIER, ALPHA).delete(CLOCK));

        service.delete(ALPHA, deleted.getId(), ORGA);
        service.delete(ALPHA, UUID.randomUUID(), ORGA);
        assertThat(service.restore(ALPHA, active.getId(), ORGA)).isSameAs(active);
        verify(persistence, never()).save(any());

        assertThatThrownBy(() -> service.delete(ALPHA, active.getId(), JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(ALPHA, deleted.getId(), COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(BETA, deleted.getId(), ORGA))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEvent() {
        NoteToOperatives created = service.create(note(EARLIER, ALPHA), "SYN text", ORGA);

        NoteToOperativesEvent event = EventAsserts.assertEvent(events.single(NoteToOperativesEvent.class),
                DcisChange.CREATED, ORGA_ID, "SYN text",
                HistoryEntries.change(HistoryOwner.of(created), HistoryAction.CREATED));
        assertThat(event.note()).isEqualTo(created);
        assertThat(savedEntry().getData()).isEqualTo("SYN text");
    }

    @Test
    void updatePublishesAnUpdatedEvent() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));

        NoteToOperatives updated = service.update(ALPHA, stored.getId(),
                note(EARLIER, ALPHA).toBuilder().name("SYN Renamed").build(), shown(stored), null, ADMIN);

        NoteToOperativesEvent event = EventAsserts.assertEvent(events.single(NoteToOperativesEvent.class),
                DcisChange.UPDATED, ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(updated), HistoryAction.MODIFIED));
        assertThat(event.note()).isEqualTo(updated);
        assertThat(savedEntry().getData()).isEqualTo("Modified note to operatives");
    }

    @Test
    void assignFactionsPublishesAnUpdatedEvent() {
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));

        NoteToOperatives assigned = service.assignFactions(ALPHA, stored.getId(), Set.of(BETA), ORGA);

        NoteToOperativesEvent event = EventAsserts.assertEvent(events.single(NoteToOperativesEvent.class),
                DcisChange.UPDATED, ORGA_ID, null,
                HistoryEntries.change(HistoryOwner.of(assigned), HistoryAction.MODIFIED));
        assertThat(event.note().getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
    }

    @Test
    void deletePublishesADeletedEventAndRestorePublishesAnUpdatedEvent() {
        NoteToOperatives active = stored(note(EARLIER, ALPHA));

        service.delete(ALPHA, active.getId(), ORGA);

        NoteToOperativesEvent deleted = EventAsserts.assertEvent(events.single(NoteToOperativesEvent.class),
                DcisChange.DELETED, ORGA_ID, null,
                HistoryEntries.change(HistoryOwner.of(active), HistoryAction.DELETED));
        assertThat(deleted.note().isDeleted()).isTrue();

        stored(deleted.note());
        service.restore(ALPHA, active.getId(), ADMIN);

        assertThat(events.history(NoteToOperativesEvent.class)).hasSize(2);
        NoteToOperativesEvent restored = EventAsserts.assertEvent(
                events.history(NoteToOperativesEvent.class).getLast(), DcisChange.UPDATED, ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(active), HistoryAction.RESTORED));
        assertThat(restored.note().isDeleted()).isFalse();
    }

    @Test
    void useCasesThatChangeNothingPublishNoEvent() {
        NoteToOperatives active = stored(note(EARLIER, ALPHA));
        NoteToOperatives deleted = stored(note(EARLIER, ALPHA).delete(CLOCK));

        service.delete(ALPHA, deleted.getId(), ORGA);
        service.restore(ALPHA, active.getId(), ORGA);

        assertThat(events.all).isEmpty();
    }

    // ---- helpers ----

    private String internalNoteSeenBy(final NoteToOperatives note, final OperativeCaller caller) {
        return service.findByIdForRequest(note.getId(), ALPHA, false, caller).orElseThrow().getInternalNote();
    }

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(entry.capture());
        return entry.getValue();
    }

    private void known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
    }

    // ---- selectable notes and title image ----

    @Test
    void aReportChoosesTheNotesThatAreActiveOnItsDay() {
        // A note is valid for one month from its start.
        NoteToOperatives active = note(EARLIER, ALPHA);
        NoteToOperatives expired = note(NOW.minusMonths(2), ALPHA);
        when(persistence.search(any(), any(), any(), any()))
                .thenReturn(new Page<>(List.of(active, expired), 0, 100, 2));

        assertThat(service.selectableForReport(ALPHA, null, JUDGE)).containsExactly(active);
        assertThat(service.selectableForReport(ALPHA, NOW.minusMonths(2), COMMANDER)).containsExactly(expired);
    }

    @Test
    void aCallerWhoMayNotReadTheNotesGetsNoChoiceAndAnUnknownFactionIsRejected() {
        assertThat(service.selectableForReport(ALPHA, NOW, PLAYER_B)).isEmpty();
        assertThatThrownBy(() -> service.selectableForReport(UNKNOWN, NOW, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        verify(persistence, never()).search(any(), any(), any(), any());
    }

    @Test
    void aReplacedTitleImageDeletesTheOldUploadOnBehalfOfTheEditor() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c3";
        NoteToOperatives stored = stored(note(EARLIER, ALPHA).toBuilder().imageUrl(upload).build());
        NoteToOperatives changes = note(EARLIER, ALPHA).toBuilder().version(null)
                .imageUrl("https://images.example.invalid/new.png").build();

        NoteToOperatives updated = service.update(ALPHA, stored.getId(), changes, shown(stored), null, ORGA);

        assertThat(updated.getImageUrl()).isEqualTo("https://images.example.invalid/new.png");
        verify(images).delete(upload, ORGA_ID);
    }

    @Test
    void anUnchangedTitleImageDeletesNothing() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c3";
        NoteToOperatives stored = stored(note(EARLIER, ALPHA).toBuilder().imageUrl(upload).build());

        service.update(ALPHA, stored.getId(), note(EARLIER, ALPHA).toBuilder().version(null).imageUrl(upload).build(), shown(stored),
                null, ORGA);

        verify(images, never()).delete(any(), any());
    }

    @Test
    void aNoteAttachesOnlyAnUploadOfTheCallerAndKeepsAnImageThatAnotherObjectUses() {
        String own = "/images/00000000-0000-4000-8000-0000000000cc";
        String foreign = "/images/00000000-0000-4000-8000-0000000000cd";
        when(images.isUploadedBy(own, ORGA_ID)).thenReturn(true);
        when(references.isReferenced(own)).thenReturn(true);
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), note(EARLIER, ALPHA).toBuilder().version(null)
                .imageUrl(foreign).build(), shown(stored), null, ORGA)).isInstanceOf(InvalidNoteToOperativesException.class);
        assertThatThrownBy(() -> service.create(note(EARLIER, ALPHA).toBuilder().imageUrl(foreign).build(), null,
                ORGA)).isInstanceOf(InvalidNoteToOperativesException.class);
        NoteToOperatives attached = stored(service.update(ALPHA, stored.getId(), note(EARLIER, ALPHA).toBuilder()
                .version(null).imageUrl(own).build(), shown(stored), null, ORGA));
        service.update(ALPHA, attached.getId(), note(EARLIER, ALPHA).toBuilder().version(null).build(), shown(attached), null, ORGA);

        assertThat(attached.getImageUrl()).isEqualTo(own);
        verify(images, never()).delete(any(), any());
    }

    @Test
    void anotherSpellingOfAnImageInUseIsTheSameImageAndIsNeverDeletedThroughANote() {
        String own = "/images/0000000a-000b-400c-800d-0000000000cc";
        when(images.isUploadedBy(own, ORGA_ID)).thenReturn(true);
        when(references.isReferenced(own)).thenReturn(true);
        NoteToOperatives stored = stored(note(EARLIER, ALPHA));

        NoteToOperatives attached = stored(service.update(ALPHA, stored.getId(), note(EARLIER, ALPHA).toBuilder()
                .version(null).imageUrl("/images/0000000a-000B-400c-800D-0000000000CC").build(), shown(stored), null, ORGA));
        service.update(ALPHA, attached.getId(), note(EARLIER, ALPHA).toBuilder().version(null).build(), shown(attached), null, ORGA);

        assertThat(attached.getImageUrl()).isEqualTo(own);
        verify(images, never()).delete(any(), any());
    }

    private NoteToOperatives stored(final NoteToOperatives value) {
        noteStore.put(value.getId(), value);
        return value;
    }

    private static NoteToOperatives note(final OffsetDateTime publishDate, final String... factions) {
        return NoteToOperatives.builder()
                .id(UUID.randomUUID())
                .version(7)
                .created(EARLIER)
                .modified(EARLIER)
                .name("SYN Note")
                .description("Synthetic note.")
                .internalNote("SYN internal")
                .publishDate(publishDate)
                .start(publishDate)
                .factions(List.of(factions))
                .build();
    }

    /** What the form shows of the stored note. */
    private static NoteToOperativesShown shown(final NoteToOperatives note) {
        return new NoteToOperativesShown(note.getPublishDate(), note.getFactions());
    }
}
