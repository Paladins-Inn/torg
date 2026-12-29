/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidReportException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeReport;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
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
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportPolicy;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.WITHOUT_PROFILE;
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
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.OTHER_COMMANDER;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Roles, tenants (ADR-043), registrations, debriefs of operatives, and history entries (ADR-053) of the report use
 * cases.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);

    @Mock
    private ReportPersistencePort persistence;
    @Mock
    private NoteToOperativesPersistencePort notes;
    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private OperativePortraitPort images;
    @Mock
    private ImageReferencePort references;
    private TitleImages titleImages;

    private final Map<UUID, Report> reportStore = new HashMap<>();
    private final Map<UUID, NoteToOperatives> noteStore = new HashMap<>();
    private final Map<UUID, Operative> operativeStore = new HashMap<>();

    private ArbitrationFixtures.RecordingEvents events;
    private ReportService service;

    private static final UUID PLAYER_C_ID = UUID.fromString("00000000-0000-4000-8000-000000000b03");
    private static final UUID PLAYER_R_ID = UUID.fromString("00000000-0000-4000-8000-000000000b05");

    private Operative opA;
    private Operative opA2;
    private Operative opB;
    private NoteToOperatives note;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        events = ServiceFixtures.events(historyPersistence);
        titleImages = new TitleImages(images, references);
        service = new ReportService(persistence, notes, operatives, CATALOG, new ReportPolicy(), events, CLOCK,
                titleImages, () -> Campaign.START);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(reportStore.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(notes.findById(any())).thenAnswer(call -> Optional.ofNullable(noteStore.get(call.getArgument(0))));
        when(operatives.findById(any()))
                .thenAnswer(call -> Optional.ofNullable(operativeStore.get(call.getArgument(0))));
        when(operatives.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(operativeStore::get).filter(Objects::nonNull).toList());
        when(operatives.findByOwner(any(UUID.class))).thenAnswer(call -> operativeStore.values().stream()
                .filter(found -> call.getArgument(0).equals(found.getOwner())).toList());

        opA = known(operative(PLAYER_A_ID, ALPHA));
        opA2 = known(operative(PLAYER_A_ID, ALPHA));
        opB = known(operative(PLAYER_B_ID, BETA));
        note = stored(note(NOW.minusDays(1), ALPHA));
    }

    @Test
    void requiresAllCollaborators() {
        ReportPolicy policy = new ReportPolicy();

        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                null, notes, operatives, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, null, operatives, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, notes, null, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, notes, operatives, null, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, notes, operatives, CATALOG, null, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, notes, operatives, CATALOG, policy, null, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, notes, operatives, CATALOG, policy, events, null, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new ReportService(
                persistence, notes, operatives, CATALOG, policy, events, CLOCK, null, () -> Campaign.START));
    }

    // ---- reading ----

    @Test
    void aReportIsVisibleToEditorsAndHandlersOfConfirmedOperativesOnly() {
        Report report = stored(report(member(opA, ParticipationStatus.CONFIRMED),
                member(opB, ParticipationStatus.TENTATIVE)));

        assertThat(service.findByIdForRequest(report.getId(), ALPHA, false, COMMANDER)).contains(report);
        assertThat(service.findByIdForRequest(report.getId(), ALPHA, false, JUDGE)).contains(report);
        assertThat(service.findByIdForRequest(report.getId(), ALPHA, false, PLAYER_A)).get()
                .extracting(Report::getCommander).isEqualTo(COMMANDER_ID);
        assertThat(service.findByIdForRequest(report.getId(), ALPHA, false, PLAYER_B)).isEmpty();
        assertThat(service.findByIdForRequest(report.getId(), ALPHA, false, OTHER_COMMANDER)).isEmpty();
        assertThat(service.findByIdForRequest(report.getId(), ALPHA, false, ANONYMOUS)).isEmpty();
    }

    @Test
    void tentativeAndDeclinedRegistrationsGrantNoReading() {
        Report tentative = stored(report(member(opA, ParticipationStatus.TENTATIVE)));
        Report declined = stored(report(member(opA, ParticipationStatus.DECLINED)));

        assertThat(service.findByIdForRequest(tentative.getId(), ALPHA, false, PLAYER_A)).isEmpty();
        assertThat(service.findByIdForRequest(declined.getId(), ALPHA, false, PLAYER_A)).isEmpty();
        assertThatThrownBy(() -> service.participants(tentative.getId(), ALPHA, PLAYER_A))
                .isInstanceOf(ReportNotFoundException.class);
    }

    @Test
    void unknownOperativesAndEmptyTeamsMakeNobodyAHandler() {
        Report vanished = stored(report(member(opA, ParticipationStatus.TENTATIVE)).withMember(
                OperativeReportDebrief.tentative(UUID.randomUUID()).withStatus(ParticipationStatus.CONFIRMED), CLOCK));
        Report empty = stored(report());

        assertThat(service.findByIdForRequest(vanished.getId(), ALPHA, false, PLAYER_A)).isEmpty();
        assertThat(service.findByIdForRequest(empty.getId(), ALPHA, false, PLAYER_A)).isEmpty();
        verify(operatives).findByIds(any());
    }

    @Test
    void reportsOfAnotherOrUnknownFactionAndDeletedOnesAreHidden() {
        Report report = stored(report());
        Report lost = stored(report().toBuilder().faction(UNKNOWN).build());
        Report deleted = stored(report().delete(CLOCK));

        assertThat(service.findByIdForRequest(report.getId(), BETA, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(report.getId(), null, false, ADMIN)).contains(report);
        assertThat(service.findByIdForRequest(lost.getId(), null, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, false, ORGA)).isEmpty();
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, true, ORGA)).contains(deleted);
        assertThatThrownBy(() -> service.findByIdForRequest(deleted.getId(), ALPHA, true, COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void searchNeedsASignedInCallerAKnownFactionAndOwnCommanderFilters() {
        Page<Report> page = new Page<>(List.of(), 0, 20, 0);
        when(persistence.search(any(), any(), any(), any())).thenReturn(page);

        assertThatThrownBy(() -> service.search(ALPHA, ReportFilter.all(), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(UNKNOWN, ReportFilter.all(), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.search(ALPHA, new ReportFilter(null, null, null, true), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(ALPHA, ReportFilter.ofCommander(COMMANDER_ID), PAGE,
                OTHER_COMMANDER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).search(any(), any(), any(), any());

        assertThat(service.search(ALPHA, ReportFilter.ofCommander(COMMANDER_ID), PAGE, COMMANDER))
                .isEqualTo(page);
        verify(persistence).search(ALPHA, ReportFilter.ofCommander(COMMANDER_ID), COMMANDER_ID, PAGE);
        assertThat(service.search(ALPHA, ReportFilter.all(), PAGE, JUDGE)).isEqualTo(page);
        verify(persistence).search(ALPHA, ReportFilter.all(), null, PAGE);
    }

    @Test
    void theCommanderListsOwnDeletedReportsWithoutTeamAndNoteAndManagersInFull() {
        Report deleted = report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder().note(note.getId()).build()
                .delete(CLOCK);
        Report active = report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder().note(note.getId()).build();
        ReportFilter filter = new ReportFilter(COMMANDER_ID, null, null, true);
        Page<Report> page = new Page<>(List.of(deleted, active), 0, 20, 2);
        when(persistence.search(ALPHA, filter, COMMANDER_ID, PAGE)).thenReturn(page);
        when(persistence.search(ALPHA, filter, null, PAGE)).thenReturn(page);

        List<Report> own = service.search(ALPHA, filter, PAGE, COMMANDER).content();
        List<Report> all = service.search(ALPHA, filter, PAGE, ADMIN).content();

        assertThat(own.getFirst().getTeam()).isEmpty();
        assertThat(own.getFirst().getNote()).isNull();
        assertThat(own.getFirst().getName()).isEqualTo("SYN Report");
        assertThat(own.getFirst().getSuccess()).isEqualTo(OutcomeLevel.SUCCESS);
        assertThat(own.getFirst().getDeleted()).isEqualTo(NOW);
        assertThat(own.getLast().getTeam()).hasSize(1);
        assertThat(own.getLast().getNote()).isEqualTo(note.getId());
        assertThat(all).extracting(Report::getNote).containsExactly(note.getId(), note.getId());
    }

    @Test
    void playersAskingForDeletedReportsGetNoErrorButOnlyTheNarrowView() {
        Report deleted = report(member(opA, ParticipationStatus.CONFIRMED)).delete(CLOCK);
        ReportFilter filter = new ReportFilter(null, null, null, true);
        when(persistence.search(ALPHA, filter, PLAYER_A_ID, PAGE))
                .thenReturn(new Page<>(List.of(deleted), 0, 20, 1));

        assertThat(service.search(ALPHA, filter, PAGE, PLAYER_A).content()).singleElement()
                .satisfies(report -> assertThat(report.getTeam()).isEmpty());
    }

    @Test
    void reportsOfAnOperativeShowStatusFactionAndSuccess() {
        Report confirmed = report(member(opA, ParticipationStatus.CONFIRMED).withDebrief("SYN text",
                OutcomeLevel.GOOD)).toBuilder().success(OutcomeLevel.OUTSTANDING).build();
        Report foreign = report().toBuilder().faction(BETA).build();
        when(persistence.findByParticipant(opA.getId(), false, null, PAGE))
                .thenReturn(new Page<>(List.of(confirmed, foreign), 0, 20, 2));

        Page<OperativeReport> result = service.reportsOfOperative(opA.getId(), ALPHA, false, PAGE, PLAYER_A);

        assertThat(result.content()).extracting(OperativeReport::report, OperativeReport::name,
                        OperativeReport::faction, OperativeReport::reportSuccess, OperativeReport::status,
                        OperativeReport::crossFaction, OperativeReport::success)
                .containsExactly(
                        tuple(confirmed.getId(), "SYN Report", ALPHA, OutcomeLevel.OUTSTANDING,
                                ParticipationStatus.CONFIRMED, false, OutcomeLevel.GOOD),
                        tuple(foreign.getId(), "SYN Report", BETA, OutcomeLevel.SUCCESS, null, true, null));
        assertThat(result.content().getFirst().date()).isEqualTo(LATER);
        assertThat(result.content().getFirst().deleted()).isNull();
    }

    @Test
    void thePersonalRatingOfAReportIsShownOnlyToTheCommanderTheManagersAndTheHandler() {
        Report report = report(member(opA, ParticipationStatus.CONFIRMED).withDebrief("SYN rating",
                OutcomeLevel.FAILED), member(opB, ParticipationStatus.CONFIRMED));
        when(persistence.findByParticipant(eq(opA.getId()), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(report), 0, 20, 1));

        for (OperativeCaller reader : List.of(PLAYER_A, COMMANDER, ORGA)) {
            OperativeReport seen = service.reportsOfOperative(opA.getId(), ALPHA, false, PAGE, reader).content()
                    .getFirst();
            assertThat(seen.success()).isEqualTo(OutcomeLevel.FAILED);
            assertThat(seen.successText()).isEqualTo("SYN rating");
        }
        OperativeReport other = service.reportsOfOperative(opA.getId(), ALPHA, false, PAGE, PLAYER_B).content()
                .getFirst();
        assertThat(other.success()).isNull();
        assertThat(other.successText()).isNull();
        assertThat(other.reportSuccess()).isEqualTo(report.getSuccess());
    }

    @Test
    void thePersonalRatingOfAnUnconfirmedOperativeIsNotShown() {
        Report report = report(member(opA, ParticipationStatus.DECLINED).withDebrief("SYN rating",
                OutcomeLevel.GOOD));
        when(persistence.findByParticipant(eq(opA.getId()), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(report), 0, 20, 1));

        for (OperativeCaller reader : List.of(PLAYER_A, COMMANDER)) {
            OperativeReport seen = service.reportsOfOperative(opA.getId(), ALPHA, false, PAGE, reader).content()
                    .getFirst();
            assertThat(seen.success()).isNull();
            assertThat(seen.successText()).isNull();
        }
    }

    @Test
    void reportsOfAnOperativeAreFilteredForOtherReadersAndHiddenFromAnonymousCallers() {
        when(persistence.findByParticipant(any(), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(), 0, 20, 0));

        service.reportsOfOperative(opA.getId(), null, false, PAGE, COMMANDER);
        verify(persistence).findByParticipant(opA.getId(), false, COMMANDER_ID, PAGE);
        service.reportsOfOperative(opA.getId(), ALPHA, true, PAGE, ORGA);
        verify(persistence).findByParticipant(opA.getId(), true, null, PAGE);

        Page<OperativeReport> anonymous = service.reportsOfOperative(opA.getId(), ALPHA, false,
                new PageRequest(1, 7), ANONYMOUS);
        assertThat(anonymous.content()).isEmpty();
        assertThat(anonymous.page()).isEqualTo(1);
        assertThat(anonymous.size()).isEqualTo(7);
        assertThatThrownBy(() -> service.reportsOfOperative(opA.getId(), ALPHA, true, PAGE, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void reportsOfMissingForeignOrUnknownFactionOperativesAreNotFound() {
        Operative lost = known(operative(PLAYER_A_ID, UNKNOWN));

        assertThatThrownBy(() -> service.reportsOfOperative(UUID.randomUUID(), ALPHA, false, PAGE, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.reportsOfOperative(opA.getId(), BETA, false, PAGE, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.reportsOfOperative(lost.getId(), null, false, PAGE, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    @Test
    void participantsAreShownAsTilesOfTheKnownOperatives() {
        Report report = stored(report(member(opA, ParticipationStatus.CONFIRMED),
                member(opB, ParticipationStatus.TENTATIVE), OperativeReportDebrief.tentative(UUID.randomUUID())));

        assertThat(service.participants(report.getId(), ALPHA, COMMANDER))
                .extracting(ParticipantTile::operative, ParticipantTile::status, ParticipantTile::crossFaction)
                .containsExactlyInAnyOrder(tuple(opA.getId(), ParticipationStatus.CONFIRMED, false),
                        tuple(opB.getId(), ParticipationStatus.TENTATIVE, true));
        assertThat(service.participants(report.getId(), ALPHA, PLAYER_A)).hasSize(2);
        assertThatThrownBy(() -> service.participants(report.getId(), ALPHA, PLAYER_B))
                .isInstanceOf(ReportNotFoundException.class);
        assertThatThrownBy(() -> service.participants(report.getId(), ALPHA, OTHER_COMMANDER))
                .isInstanceOf(ReportNotFoundException.class).hasMessageContaining(report.getId().toString());
    }

    @Test
    void theNoteOfAReportIsShownToReadersOfBoth() {
        Report report = stored(report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder()
                .note(note.getId()).build());

        assertThat(service.noteOfReport(report.getId(), ALPHA, PLAYER_A)).get()
                .extracting(NoteToOperatives::getInternalNote).isNull();
        assertThat(service.noteOfReport(report.getId(), ALPHA, ORGA)).get()
                .extracting(NoteToOperatives::getInternalNote).isEqualTo("SYN internal");
        assertThat(service.noteOfReport(report.getId(), ALPHA, PLAYER_B)).isEmpty();
    }

    @Test
    void missingDeletedOrUnpublishedNotesOfAReportAreNotShown() {
        Report withoutNote = stored(report(member(opA, ParticipationStatus.CONFIRMED)));
        Report ofMissing = stored(report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder()
                .note(UUID.randomUUID()).build());
        Report ofDeleted = stored(report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder()
                .note(stored(note(EARLIER, ALPHA).delete(CLOCK)).getId()).build());
        Report ofUnpublished = stored(report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder()
                .note(stored(note(LATER, ALPHA)).getId()).build());

        assertThat(service.noteOfReport(withoutNote.getId(), ALPHA, ORGA)).isEmpty();
        assertThat(service.noteOfReport(ofMissing.getId(), ALPHA, ORGA)).isEmpty();
        assertThat(service.noteOfReport(ofDeleted.getId(), ALPHA, ORGA)).isEmpty();
        assertThat(service.noteOfReport(ofUnpublished.getId(), ALPHA, PLAYER_A)).isEmpty();
        assertThat(service.noteOfReport(ofUnpublished.getId(), ALPHA, ORGA)).isPresent();
    }

    // ---- registration views ----

    @Test
    void includeDeletedShowsTheTeamAndTheNoteOfADeletedReportToManagersOnly() {
        Report deleted = stored(report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder().note(note.getId())
                .build().delete(CLOCK));

        assertThat(service.participants(deleted.getId(), ALPHA, true, ORGA)).extracting(ParticipantTile::operative)
                .containsExactly(opA.getId());
        assertThat(service.noteOfReport(deleted.getId(), ALPHA, true, ORGA)).get()
                .extracting(NoteToOperatives::getId).isEqualTo(note.getId());
        assertThat(service.noteOfReport(deleted.getId(), ALPHA, false, ORGA)).isEmpty();
        assertThatThrownBy(() -> service.participants(deleted.getId(), ALPHA, true, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.noteOfReport(deleted.getId(), ALPHA, true, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void editorsSeeTheRegistrationViewOfAReportWithCommanderButWithoutLocation() {
        Report report = stored(report());

        RegistrationView view = service.findForRegistration(report.getId(), ALPHA, COMMANDER).orElseThrow();

        assertThat(view.type()).isEqualTo(ActivityType.REPORT);
        assertThat(view.id()).isEqualTo(report.getId());
        assertThat(view.name()).isEqualTo("SYN Report");
        assertThat(view.faction()).isEqualTo(ALPHA);
        assertThat(view.date()).isEqualTo(LATER);
        assertThat(view.location()).isNull();
        assertThat(view.commander()).isEqualTo(new ProfileName(COMMANDER_ID, "SYN Commander"));
    }

    @Test
    void handlersWithAnActiveOperativeSeeTheViewEvenWithoutReadingTheReport() {
        Report report = stored(report(member(opA, ParticipationStatus.CONFIRMED)));

        assertThat(service.findForRegistration(report.getId(), ALPHA, PLAYER_B)).get()
                .satisfies(view -> {
                    assertThat(view.name()).isEqualTo("SYN Report");
                    assertThat(view.commander()).isNull();
                });
        assertThat(service.findForRegistration(report.getId(), null, PLAYER_A)).get()
                .extracting(RegistrationView::commander).isEqualTo(new ProfileName(COMMANDER_ID, "SYN Commander"));
    }

    @Test
    void theRegistrationViewOfAReportIsEmptyWithoutActiveOperativeAndForAnonymousDeletedOrForeignReports() {
        Report report = stored(report());
        Report deleted = stored(report().delete(CLOCK));
        known(operative(PLAYER_R_ID, ALPHA).retire(CLOCK));
        known(operative(null, ALPHA));
        OperativeCaller retiredOnly = new OperativeCaller("test-player-r", java.util.Set.of("PLAYER"), PLAYER_R_ID);
        OperativeCaller pseudonym = WITHOUT_PROFILE;

        assertThat(service.findForRegistration(report.getId(), ALPHA, retiredOnly)).isEmpty();
        assertThat(service.findForRegistration(report.getId(), ALPHA, pseudonym)).isEmpty();
        assertThat(service.findForRegistration(report.getId(), ALPHA, OTHER_COMMANDER)).isEmpty();
        assertThat(service.findForRegistration(report.getId(), ALPHA, ANONYMOUS)).isEmpty();
        assertThat(service.findForRegistration(report.getId(), BETA, COMMANDER)).isEmpty();
        assertThat(service.findForRegistration(deleted.getId(), ALPHA, COMMANDER)).isEmpty();
        assertThat(service.findForRegistration(UUID.randomUUID(), ALPHA, ADMIN)).isEmpty();
    }

    @Test
    void mayRegisterForAReportTellsWhetherARegistrationWouldBeAccepted() {
        Operative retired = known(operative(PLAYER_A_ID, ALPHA).retire(CLOCK));
        Report open = stored(report());
        Report deleted = stored(report().delete(CLOCK));
        Report registered = stored(report(member(opA, ParticipationStatus.TENTATIVE)));
        Report declined = stored(report(member(opA, ParticipationStatus.DECLINED)));

        assertThat(service.mayRegister(ALPHA, open.getId(), opA.getId(), PLAYER_A)).isTrue();
        assertThat(service.mayRegister(null, open.getId(), opB.getId(), PLAYER_B)).isTrue();
        assertThat(service.mayRegister(ALPHA, open.getId(), opA.getId(), COMMANDER)).isTrue();
        assertThat(service.mayRegister(ALPHA, open.getId(), opB.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, open.getId(), retired.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, open.getId(), UUID.randomUUID(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, deleted.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(BETA, open.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, registered.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, registered.getId(), opA.getId(), COMMANDER)).isFalse();
        assertThat(service.mayRegister(ALPHA, declined.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, declined.getId(), opA.getId(), COMMANDER)).isTrue();
        verify(persistence, never()).save(any());
    }

    @Test
    void aCallerWithoutAProfileHandsInNoReport() {
        assertThatThrownBy(() -> service.create(report(), null, WITHOUT_PROFILE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void theRegistrationViewNamesNoCommanderForAReportOfTheOrganisation() {
        Report orphaned = stored(report().toBuilder().commander(null).commanderName(null).build());

        assertThat(service.findForRegistration(orphaned.getId(), ALPHA, JUDGE)).get()
                .extracting(RegistrationView::commander).isNull();
    }

    @Test
    void anOperativeOfAnotherOwnerMakesNobodyAHandlerWithAnActiveOperative() {
        UUID stranger = UUID.fromString("00000000-0000-4000-8000-000000000c09");
        OperativeCaller callerOfStranger = new OperativeCaller("test-stranger", java.util.Set.of("PLAYER"), stranger);
        Report open = stored(report());
        when(operatives.findByOwner(stranger)).thenReturn(List.of(opA));

        assertThat(service.findForRegistration(open.getId(), ALPHA, callerOfStranger)).isEmpty();
    }

    // ---- create ----

    @Test
    void commandersHandInReportsAndBecomeTheirCommander() {
        Report submitted = report(member(opA, ParticipationStatus.CONFIRMED)).toBuilder().commander(UUID.randomUUID()).commanderName("forged")
                .note(note.getId()).deleted(EARLIER).build();

        Report created = service.create(submitted, null, COMMANDER);

        assertThat(created.getId()).isNotEqualTo(submitted.getId());
        assertThat(created.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(created.getTeam()).isEmpty();
        assertThat(created.getNote()).isEqualTo(note.getId());
        assertThat(created.isDeleted()).isFalse();
        HistoryEntry entry = savedEntry();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.REPORT);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(COMMANDER_ID);
        assertThat(entry.getData()).isEqualTo("Created report");
    }

    @Test
    void managersHandInReportsAndPlayersDoNot() {
        assertThat(service.create(report(), "Handed in by the orga.", ORGA).getCommander()).isEqualTo(ORGA_ID);
        assertThat(savedEntry().getData()).isEqualTo("Handed in by the orga.");

        assertThatThrownBy(() -> service.create(report(), null, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.create(report(), null, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void createChecksTheFactionAndTheNote() {
        NoteToOperatives alphaAndDelta = stored(note(EARLIER, "syn-delta", ALPHA));
        NoteToOperatives deleted = stored(note(EARLIER, ALPHA).delete(CLOCK));
        NoteToOperatives unpublished = stored(note(LATER, ALPHA));

        assertThat(violations(() -> service.create(report().toBuilder().faction(UNKNOWN).build(), null, COMMANDER)))
                .containsExactly(tuple("faction", Violation.UNKNOWN_FACTION));
        assertThat(violations(() -> service.create(report().toBuilder().faction(null).note(note.getId()).build(),
                null, COMMANDER))).containsExactly(tuple("faction", Violation.REQUIRED));
        assertThat(violations(() -> service.create(report().toBuilder().faction(" ").note(note.getId()).build(),
                null, COMMANDER))).containsExactly(tuple("faction", Violation.REQUIRED));
        assertThat(violations(() -> service.create(report().toBuilder().note(UUID.randomUUID()).build(), null,
                COMMANDER))).containsExactly(tuple("note", Violation.UNKNOWN_NOTE));
        assertThat(violations(() -> service.create(report().toBuilder().note(deleted.getId()).build(), null,
                ORGA))).containsExactly(tuple("note", Violation.UNKNOWN_NOTE));
        assertThat(violations(() -> service.create(report().toBuilder().note(unpublished.getId()).build(), null,
                COMMANDER))).containsExactly(tuple("note", Violation.UNKNOWN_NOTE));
        assertThatThrownBy(() -> service.create(report().toBuilder().faction(BETA).note(alphaAndDelta.getId())
                .build(), null, COMMANDER)).isInstanceOfSatisfying(InvalidReportException.class, exception -> {
                    assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                            .containsExactly(tuple("faction", Violation.FACTION_NOT_IN_NOTE));
                    assertThat(exception.violationCodes().getFirst().args()).containsExactly("syn-alpha, syn-delta");
                });
        assertThat(violations(() -> service.create(report().toBuilder().name(" ").build(),
                ServiceFixtures.tooLongEntry(), COMMANDER)))
                .containsExactly(tuple("name", Violation.REQUIRED), tuple("historyEntry", Violation.LENGTH));
        verify(persistence, never()).save(any());
    }

    @Test
    void aReportAnswersOnlyANoteThatIsActiveOnTheDayOfTheReport() {
        // The validity of a note is one month from its start; the report is dated LATER (ten days from now).
        NoteToOperatives expired = stored(note(NOW.minusMonths(2), ALPHA));
        NoteToOperatives laterThatDay = stored(note(EARLIER, ALPHA).toBuilder()
                .start(LATER.withHour(23)).build());
        NoteToOperatives endedThatMorning = stored(note(EARLIER, ALPHA).toBuilder()
                .start(LATER.withHour(1).minusDays(1)).period(java.time.Period.ofDays(1)).build());

        assertThat(violations(() -> service.create(report().toBuilder().note(expired.getId()).build(), null,
                COMMANDER))).containsExactly(tuple("note", Violation.NOTE_NOT_ACTIVE));
        assertThat(service.create(report().toBuilder().note(laterThatDay.getId()).build(), null, COMMANDER)
                .getNote()).isEqualTo(laterThatDay.getId());
        assertThat(service.create(report().toBuilder().note(endedThatMorning.getId()).build(), null, COMMANDER)
                .getNote()).isEqualTo(endedThatMorning.getId());
    }

    @Test
    void aReportWithoutDateIsRejectedByThePolicyOnly() {
        assertThat(violations(() -> service.create(report().toBuilder().date(null).note(note.getId()).build(), null,
                COMMANDER))).containsExactly(tuple("date", Violation.REQUIRED));
    }

    @Test
    void aReplacedTitleImageDeletesTheOldUploadOnBehalfOfTheCommander() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c1";
        Report stored = stored(report().toBuilder().imageUrl(upload).build());
        Report changes = report().toBuilder().version(null).imageUrl("https://images.example.invalid/new.png").build();

        Report updated = service.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(updated.getImageUrl()).isEqualTo("https://images.example.invalid/new.png");
        verify(images).delete(upload, COMMANDER_ID);
    }

    @Test
    void anUnchangedOrMissingTitleImageDeletesNothing() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c1";
        Report withImage = stored(report().toBuilder().imageUrl(upload).build());
        Report withoutImage = stored(report());

        service.update(ALPHA, withImage.getId(), report().toBuilder().version(null).imageUrl(upload).build(), null,
                COMMANDER);
        service.update(ALPHA, withoutImage.getId(), report().toBuilder().version(null).build(), null, COMMANDER);

        verify(images, never()).delete(any(), any());
    }

    @Test
    void anOrgaAttachesThePortraitOfTheCommanderButReplacingItNeverDeletesThePortrait() {
        // The attack of the review: the orga attaches another image of the commander, for example a portrait, and
        // replaces it again. The image belongs to the commander, but an operative still uses it, so it stays.
        String portrait = "/images/00000000-0000-4000-8000-0000000000c7";
        when(images.isUploadedBy(portrait, COMMANDER_ID)).thenReturn(true);
        when(references.isReferenced(portrait)).thenReturn(true);
        Report stored = stored(report());

        Report attached = service.update(ALPHA, stored.getId(), report().toBuilder().version(null).imageUrl(portrait)
                .build(), null, ORGA);
        stored(attached);
        service.update(ALPHA, attached.getId(), report().toBuilder().version(null)
                .imageUrl("https://images.example.invalid/new.png").build(), null, ORGA);

        assertThat(attached.getImageUrl()).isEqualTo(portrait);
        verify(images, never()).delete(any(), any());
    }

    @Test
    void anotherSpellingOfThePortraitIsTheSameImageAndIsNeverDeletedThroughAReport() {
        // The parser differential of the review: an upper-case or mixed-case UUID names the same image.
        String portrait = "/images/0000000a-000b-400c-800d-0000000000c7";
        when(images.isUploadedBy(portrait, COMMANDER_ID)).thenReturn(true);
        when(references.isReferenced(portrait)).thenReturn(true);
        for (String spelling : List.of("/images/0000000A-000B-400C-800D-0000000000C7",
                "/images/0000000a-000B-400c-800D-0000000000c7")) {
            Report stored = stored(report());

            Report attached = stored(service.update(ALPHA, stored.getId(), report().toBuilder().version(null)
                    .imageUrl(spelling).build(), null, ORGA));
            service.update(ALPHA, attached.getId(), report().toBuilder().version(null).build(), null, ORGA);

            assertThat(attached.getImageUrl()).as("stored in the canonical form").isEqualTo(portrait);
        }
        verify(images, never()).delete(any(), any());
    }

    @Test
    void anUploadOfAThirdUserIsNeverAttachedToAReport() {
        String foreign = "/images/00000000-0000-4000-8000-0000000000c8";
        Report stored = stored(report());

        assertThat(violations(() -> service.update(ALPHA, stored.getId(), report().toBuilder().version(null)
                .imageUrl(foreign).build(), null, ORGA))).containsExactly(tuple("imageUrl", Violation.IMAGE_FOREIGN));
        assertThat(violations(() -> service.create(report().toBuilder().imageUrl(foreign).build(), null,
                COMMANDER))).containsExactly(tuple("imageUrl", Violation.IMAGE_FOREIGN));
        verify(persistence, never()).save(any());
    }

    @Test
    void anUnusedUploadOfTheCallerOrTheCommanderIsDeletedOnBehalfOfBoth() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c9";
        when(images.isUploadedBy(upload, ORGA.profileId())).thenReturn(true);
        Report stored = stored(report());

        Report attached = service.update(ALPHA, stored.getId(), report().toBuilder().version(null).imageUrl(upload)
                .build(), null, ORGA);
        stored(attached);
        service.update(ALPHA, attached.getId(), report().toBuilder().version(null).build(), null, ORGA);

        verify(images).delete(upload, COMMANDER_ID);
        verify(images).delete(upload, ORGA.profileId());
    }

    @Test
    void anInvalidTitleImageIsRejected() {
        assertThat(violations(() -> service.create(report().toBuilder().imageUrl("http://insecure.invalid/a.png")
                .build(), null, COMMANDER))).containsExactly(tuple("imageUrl", Violation.IMAGE_URL));
    }

    // ---- update ----

    @Test
    void aChangeOfTheFactionResetsConfirmationsOfOperativesOfOtherFactionsAndKeepsTheirDebriefs() {
        Operative opC = known(operative(PLAYER_C_ID, ALPHA));
        UUID vanished = UUID.randomUUID();
        Report stored = stored(report(
                member(opA, ParticipationStatus.CONFIRMED).withDebrief("SYN text", OutcomeLevel.GOOD),
                member(opB, ParticipationStatus.CONFIRMED), member(opA2, ParticipationStatus.TENTATIVE),
                member(opC, ParticipationStatus.DECLINED),
                OperativeReportDebrief.tentative(vanished).withStatus(ParticipationStatus.CONFIRMED)));
        Report changes = report().toBuilder().version(stored.getVersion()).name("SYN Renamed").faction(BETA).build();

        Report updated = service.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(updated.getName()).isEqualTo("SYN Renamed");
        assertThat(updated.getFaction()).isEqualTo(BETA);
        assertThat(updated.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(updated.getTeam()).extracting(OperativeReportDebrief::getOperative,
                        OperativeReportDebrief::getStatus, OperativeReportDebrief::getSuccess)
                .containsExactlyInAnyOrder(
                        tuple(opA.getId(), ParticipationStatus.TENTATIVE, OutcomeLevel.GOOD),
                        tuple(opB.getId(), ParticipationStatus.CONFIRMED, null),
                        tuple(opA2.getId(), ParticipationStatus.TENTATIVE, null),
                        tuple(opC.getId(), ParticipationStatus.DECLINED, null),
                        tuple(vanished, ParticipationStatus.CONFIRMED, null));
        assertThat(savedEntry().getData()).isEqualTo("Modified report");
    }

    @Test
    void withoutAChangeOfTheFactionAllConfirmationsStay() {
        Report stored = stored(report(member(opA, ParticipationStatus.CONFIRMED),
                member(opB, ParticipationStatus.CONFIRMED)));
        Report changes = report().toBuilder().version(null).name("SYN Renamed").build();

        Report updated = service.update(null, stored.getId(), changes, "Renamed.", ADMIN);

        assertThat(updated.getTeam()).extracting(OperativeReportDebrief::getStatus)
                .containsOnly(ParticipationStatus.CONFIRMED);
        assertThat(savedEntry().getData()).isEqualTo("Renamed.");
        verify(operatives, never()).findByIds(any());
    }

    @Test
    void updateDetectsConcurrentChangesInvalidDataForeignEditorsAndMissingReports() {
        Report stored = stored(report());
        Report deleted = stored(report().delete(CLOCK));
        Report outdated = report().toBuilder().version(stored.getVersion() + 1).build();

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), outdated, null, COMMANDER))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, exception -> {
                    assertThat(exception.getType()).isEqualTo(HistoryOwnerType.REPORT);
                    assertThat(exception.getId()).isEqualTo(stored.getId());
                });
        assertThat(violations(() -> service.update(ALPHA, stored.getId(), report().toBuilder().date(null).build(),
                null, COMMANDER))).containsExactly(tuple("date", Violation.REQUIRED));
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), report(), null, OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(ALPHA, deleted.getId(), report(), null, COMMANDER))
                .isInstanceOf(ReportNotFoundException.class);
        assertThatThrownBy(() -> service.update(BETA, stored.getId(), report(), null, COMMANDER))
                .isInstanceOf(ReportNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- delete and restore ----

    @Test
    void theCommanderDeletesAndAManagerRestoresTheReport() {
        Report active = stored(report());

        service.delete(ALPHA, active.getId(), COMMANDER);

        ArgumentCaptor<Report> report = ArgumentCaptor.forClass(Report.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(report.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(report.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted report");

        stored(report.getValue());
        assertThat(service.restore(ALPHA, active.getId(), JUDGE).isDeleted()).isFalse();
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, times(2)).save(any());
        verify(historyPersistence, times(2)).append(entries.capture());
        assertThat(entries.getAllValues().getLast().getData()).isEqualTo("Restored report");
    }

    @Test
    void deleteAndRestoreDoNothingTwiceAndDenyOtherUsers() {
        Report active = stored(report());
        Report deleted = stored(report().delete(CLOCK));

        service.delete(ALPHA, deleted.getId(), COMMANDER);
        service.delete(ALPHA, UUID.randomUUID(), PLAYER_A);
        assertThat(service.restore(ALPHA, active.getId(), COMMANDER)).isSameAs(active);
        verify(persistence, never()).save(any());

        assertThatThrownBy(() -> service.delete(ALPHA, active.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(ALPHA, deleted.getId(), OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(BETA, deleted.getId(), ORGA))
                .isInstanceOf(ReportNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- registrations ----

    @Test
    void handlersRegisterTheirOperativesTentativelyAlsoAcrossFactions() {
        Report stored = stored(report());

        Report own = service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);
        Report cross = service.register(ALPHA, stored.getId(), opB.getId(), PLAYER_B);

        assertThat(own.member(opA.getId())).get().extracting(OperativeReportDebrief::getStatus)
                .isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(own.getName()).isNull();
        assertThat(own.getCommander()).isNull();
        assertThat(cross.member(opB.getId())).get().extracting(OperativeReportDebrief::getStatus)
                .isEqualTo(ParticipationStatus.TENTATIVE);
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, times(2)).save(any());
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entries.capture());
        // The registration also writes entries of the operative and of the profile: only those of the report here.
        assertThat(entries.getAllValues()).filteredOn(found -> found.getOwnerType() == HistoryOwnerType.REPORT)
                .extracting(HistoryEntry::getData, HistoryEntry::getCreator,
                        HistoryEntry::getOwnerType)
                .containsExactly(
                        tuple("Registered operative " + opA.getId(), PLAYER_A_ID, HistoryOwnerType.REPORT),
                        tuple("Registered operative " + opB.getId(), PLAYER_B_ID, HistoryOwnerType.REPORT));
    }

    @Test
    void registrationNeedsTheHandlerAnActiveOperativeAndAnActiveReport() {
        Report stored = stored(report());
        Report deleted = stored(report().delete(CLOCK));
        Operative retired = known(operative(PLAYER_A_ID, ALPHA).retire(CLOCK));

        assertThatThrownBy(() -> service.register(ALPHA, stored.getId(), opB.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.register(ALPHA, stored.getId(), UUID.randomUUID(), PLAYER_A))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThat(violations(() -> service.register(ALPHA, stored.getId(), retired.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.RETIRED));
        assertThatThrownBy(() -> service.register(ALPHA, deleted.getId(), opA.getId(), PLAYER_A))
                .isInstanceOf(ReportNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void aDeclinedRegistrationBlocksTheHandlerButNotTheCommander() {
        Report tentative = stored(report(member(opA, ParticipationStatus.TENTATIVE)));
        Report declined = stored(report(member(opA, ParticipationStatus.DECLINED)));

        Report again = service.register(ALPHA, tentative.getId(), opA.getId(), PLAYER_A);
        assertThat(again.getId()).isEqualTo(tentative.getId());
        assertThat(again.getName()).isNull();
        assertThat(again.getCommander()).isNull();
        assertThat(again.getTeam()).extracting(OperativeReportDebrief::getOperative).containsExactly(opA.getId());
        assertThat(violations(() -> service.register(ALPHA, declined.getId(), opA.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.REGISTRATION_BLOCKED));
        verify(persistence, never()).save(any());

        assertThat(service.register(ALPHA, declined.getId(), opA.getId(), COMMANDER).member(opA.getId())).get()
                .extracting(OperativeReportDebrief::getStatus).isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void theCommanderAndTheManagersConfirmRegistrationsOfTheOwnFaction() {
        Report stored = stored(report(member(opA, ParticipationStatus.TENTATIVE)));
        Report confirmed = stored(report(member(opA, ParticipationStatus.CONFIRMED)));

        assertThat(service.confirm(ALPHA, stored.getId(), opA.getId(), false, JUDGE).member(opA.getId())).get()
                .extracting(OperativeReportDebrief::getStatus).isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(savedEntry().getData()).isEqualTo("Confirmed operative " + opA.getId());
        assertThat(service.confirm(ALPHA, confirmed.getId(), opA.getId(), false, COMMANDER)).isSameAs(confirmed);
        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), opA.getId(), false, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(violations(() -> service.confirm(ALPHA, stored.getId(), opB.getId(), false, COMMANDER)))
                .containsExactly(tuple("operative", Violation.NOT_A_PARTICIPANT));
    }

    @Test
    void theCommanderConfirmsOperativesOfOtherFactionsOnlyExplicitlyAndOrgaNever() {
        Report stored = stored(report(member(opB, ParticipationStatus.TENTATIVE),
                OperativeReportDebrief.tentative(UUID.randomUUID())));
        UUID vanished = stored.getTeam().stream().map(OperativeReportDebrief::getOperative)
                .filter(id -> !id.equals(opB.getId())).findFirst().orElseThrow();

        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), opB.getId(), true, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), opB.getId(), false, COMMANDER))
                .isInstanceOfSatisfying(InvalidReportException.class, exception -> {
                    assertThat(exception.violationCodes()).extracting(Violation::code)
                            .containsExactly(Violation.FACTION_MISMATCH);
                    assertThat(exception.violationCodes().getFirst().args()).containsExactly(BETA, ALPHA);
                });
        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), vanished, false, COMMANDER))
                .isInstanceOf(OperativeNotFoundException.class);
        verify(persistence, never()).save(any());

        assertThat(service.confirm(ALPHA, stored.getId(), opB.getId(), true, COMMANDER).member(opB.getId())).get()
                .extracting(OperativeReportDebrief::getStatus).isEqualTo(ParticipationStatus.CONFIRMED);
    }

    @Test
    void decliningARegistrationDropsTheDebriefOfTheOperative() {
        Report stored = stored(report(member(opA, ParticipationStatus.CONFIRMED)
                .withDebrief("SYN text", OutcomeLevel.GOOD)));
        Report declined = stored(report(member(opA, ParticipationStatus.DECLINED)));

        OperativeReportDebrief result = service.decline(ALPHA, stored.getId(), opA.getId(), COMMANDER)
                .member(opA.getId()).orElseThrow();

        assertThat(result.getStatus()).isEqualTo(ParticipationStatus.DECLINED);
        assertThat(result.getDescription()).isNull();
        assertThat(result.getSuccess()).isNull();
        assertThat(savedEntry().getData()).isEqualTo("Declined operative " + opA.getId());
        assertThat(service.decline(ALPHA, declined.getId(), opA.getId(), COMMANDER)).isSameAs(declined);
        assertThatThrownBy(() -> service.decline(ALPHA, stored.getId(), opA.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void handlersRemoveTheirRegistrationsUnlessTheyWereDeclined() {
        Report tentative = stored(report(member(opA, ParticipationStatus.TENTATIVE)));
        Report declined = stored(report(member(opA, ParticipationStatus.DECLINED)));

        assertThat(service.unregister(ALPHA, tentative.getId(), opA.getId(), PLAYER_A).getTeam()).isEmpty();
        assertThat(savedEntry().getData()).isEqualTo("Unregistered operative " + opA.getId());
        assertThat(violations(() -> service.unregister(ALPHA, declined.getId(), opA.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.REGISTRATION_BLOCKED));
        assertThatThrownBy(() -> service.unregister(ALPHA, declined.getId(), opA.getId(), PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);
        Report byCommander = service.unregister(ALPHA, declined.getId(), opA.getId(), COMMANDER);
        assertThat(byCommander.getTeam()).isEmpty();
        assertThat(byCommander.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(byCommander.getName()).isEqualTo("SYN Report");
    }

    @Test
    void aHandlerWithoutReadingRegistersAndGetsOnlyTheirOwnEntryBack() {
        Operative opC = known(operative(PLAYER_C_ID, ALPHA));
        Report stored = stored(report(member(opC, ParticipationStatus.CONFIRMED)));

        Report reduced = service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(reduced.getId()).isEqualTo(stored.getId());
        assertThat(reduced.getVersion()).isEqualTo(stored.getVersion());
        assertThat(reduced.getFaction()).isEqualTo(ALPHA);
        assertThat(reduced.getName()).isNull();
        assertThat(reduced.getCommander()).isNull();
        assertThat(reduced.getDate()).isNull();
        assertThat(reduced.getSuccess()).isNull();
        assertThat(reduced.getTeam()).extracting(OperativeReportDebrief::getOperative, OperativeReportDebrief::getStatus)
                .containsExactly(tuple(opA.getId(), ParticipationStatus.TENTATIVE));
        ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
        verify(persistence).save(saved.capture());
        assertThat(saved.getValue().getTeam()).extracting(OperativeReportDebrief::getOperative)
                .containsExactlyInAnyOrder(opA.getId(), opC.getId());
        assertThat(saved.getValue().getName()).isEqualTo("SYN Report");
    }

    @Test
    void registeringAgainWithoutReadingRevealsNothingMore() {
        Operative opC = known(operative(PLAYER_C_ID, ALPHA));
        Report stored = stored(report(member(opA, ParticipationStatus.TENTATIVE),
                member(opC, ParticipationStatus.CONFIRMED)).toBuilder().success(OutcomeLevel.GOOD).build());
        Report readable = stored(report(member(opA, ParticipationStatus.TENTATIVE),
                member(opA2, ParticipationStatus.CONFIRMED)));

        Report reduced = service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);
        Report full = service.register(ALPHA, readable.getId(), opA.getId(), PLAYER_A);
        Report byCommander = service.register(ALPHA, stored.getId(), opA.getId(), COMMANDER);

        assertThat(reduced.getId()).isEqualTo(stored.getId());
        assertThat(reduced.getVersion()).isEqualTo(stored.getVersion());
        assertThat(reduced.getFaction()).isEqualTo(ALPHA);
        assertThat(reduced.getName()).isNull();
        assertThat(reduced.getCommander()).isNull();
        assertThat(reduced.getDate()).isNull();
        assertThat(reduced.getSuccess()).isNull();
        assertThat(reduced.getTeam()).extracting(OperativeReportDebrief::getOperative, OperativeReportDebrief::getStatus)
                .containsExactly(tuple(opA.getId(), ParticipationStatus.TENTATIVE));
        assertThat(full).isSameAs(readable);
        assertThat(byCommander).isSameAs(stored);
        verify(persistence, never()).save(any());
    }

    @Test
    void aTentativelyRegisteredHandlerReadsTheReportOnlyAfterTheConfirmation() {
        Report stored = stored(report());
        stored(service.register(ALPHA, stored.getId(), opA.getId(), COMMANDER));

        assertThat(service.findByIdForRequest(stored.getId(), ALPHA, false, PLAYER_A)).isEmpty();

        // the commander consented by registering; the owner confirms
        stored(service.confirm(ALPHA, stored.getId(), opA.getId(), false, PLAYER_A));

        assertThat(service.findByIdForRequest(stored.getId(), ALPHA, false, PLAYER_A)).get()
                .satisfies(report -> {
                    assertThat(report.getCommander()).isEqualTo(COMMANDER_ID);
                    assertThat(report.getName()).isEqualTo("SYN Report");
                });
    }

    @Test
    void editorsAndReadingHandlersGetTheFullReportBack() {
        Report stored = stored(report(member(opA2, ParticipationStatus.CONFIRMED)));

        Report byCommander = service.register(ALPHA, stored.getId(), opA.getId(), COMMANDER);
        Report byReader = service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(byCommander.getName()).isEqualTo("SYN Report");
        assertThat(byCommander.getTeam()).hasSize(2);
        assertThat(byReader.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(byReader.getTeam()).hasSize(2);
    }

    @Test
    void unregisteringWithoutReadingReturnsTheReducedReportWithoutTheEntry() {
        Report tentative = stored(report(member(opA, ParticipationStatus.TENTATIVE),
                member(opB, ParticipationStatus.CONFIRMED)));
        Report readable = stored(report(member(opA, ParticipationStatus.TENTATIVE),
                member(opA2, ParticipationStatus.CONFIRMED)));

        Report reduced = service.unregister(ALPHA, tentative.getId(), opA.getId(), PLAYER_A);
        Report full = service.unregister(ALPHA, readable.getId(), opA.getId(), PLAYER_A);

        assertThat(reduced.getId()).isEqualTo(tentative.getId());
        assertThat(reduced.getVersion()).isEqualTo(tentative.getVersion());
        assertThat(reduced.getFaction()).isEqualTo(ALPHA);
        assertThat(reduced.getTeam()).isEmpty();
        assertThat(reduced.getName()).isNull();
        assertThat(reduced.getCommander()).isNull();
        assertThat(full.getName()).isEqualTo("SYN Report");
        assertThat(full.getTeam()).extracting(OperativeReportDebrief::getOperative).containsExactly(opA2.getId());
    }

    @Test
    void anOwnerWithoutReadingGetsTheReducedReportBackFromAConfirmation() {
        Report waiting = stored(report(OperativeReportDebrief.registered(opA.getId(), false, false),
                member(opB, ParticipationStatus.CONFIRMED)));

        Report reduced = service.confirm(ALPHA, waiting.getId(), opA.getId(), false, PLAYER_A);

        assertThat(reduced.getId()).isEqualTo(waiting.getId());
        assertThat(reduced.getVersion()).isEqualTo(waiting.getVersion());
        assertThat(reduced.getFaction()).isEqualTo(ALPHA);
        assertThat(reduced.getName()).isNull();
        assertThat(reduced.getCommander()).isNull();
        assertThat(reduced.getTeam()).extracting(OperativeReportDebrief::getOperative).containsExactly(opA.getId());
        assertThat(reduced.member(opA.getId())).get().extracting(OperativeReportDebrief::getStatus)
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void anOwnerWhoCompletesTheConfirmationReadsTheReportAndGetsItFullBack() {
        Report waiting = stored(report(OperativeReportDebrief.registered(opA.getId(), false, true),
                member(opB, ParticipationStatus.CONFIRMED)));

        Report full = service.confirm(ALPHA, waiting.getId(), opA.getId(), false, PLAYER_A);

        assertThat(full.getName()).isEqualTo("SYN Report");
        assertThat(full.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(full.getTeam()).hasSize(2);
    }

    @Test
    void aConfirmationThatChangesNothingGivesTheReadingCallerTheFullReport() {
        Report confirmed = stored(report(member(opA, ParticipationStatus.CONFIRMED),
                member(opB, ParticipationStatus.CONFIRMED)));

        Report full = service.confirm(ALPHA, confirmed.getId(), opA.getId(), false, PLAYER_A);
        Report byCommander = service.confirm(ALPHA, confirmed.getId(), opA.getId(), false, COMMANDER);

        assertThat(full.getName()).isEqualTo("SYN Report");
        assertThat(full.getTeam()).hasSize(2);
        assertThat(byCommander).isSameAs(confirmed);
        verify(persistence, never()).save(any());
    }

    @Test
    void anOwnerWithoutReadingGetsTheReducedReportBackFromADecline() {
        Report waiting = stored(report(OperativeReportDebrief.registered(opA.getId(), false, false),
                member(opB, ParticipationStatus.CONFIRMED)));
        Report declined = stored(report(OperativeReportDebrief.tentative(opA.getId()).declined(),
                member(opB, ParticipationStatus.CONFIRMED)));

        Report changed = service.decline(ALPHA, waiting.getId(), opA.getId(), PLAYER_A);
        Report unchanged = service.decline(ALPHA, declined.getId(), opA.getId(), PLAYER_A);

        for (Report reduced : List.of(changed, unchanged)) {
            assertThat(reduced.getFaction()).isEqualTo(ALPHA);
            assertThat(reduced.getName()).isNull();
            assertThat(reduced.getCommander()).isNull();
            assertThat(reduced.getTeam()).extracting(OperativeReportDebrief::getOperative)
                    .containsExactly(opA.getId());
            assertThat(reduced.member(opA.getId())).get().extracting(OperativeReportDebrief::getStatus)
                    .isEqualTo(ParticipationStatus.DECLINED);
        }
        assertThat(changed.getId()).isEqualTo(waiting.getId());
        assertThat(unchanged.getId()).isEqualTo(declined.getId());
    }

    @Test
    void anOwnerWhoReadsTheReportGetsItFullBackFromADecline() {
        Report waiting = stored(report(OperativeReportDebrief.registered(opA.getId(), false, false),
                member(opA2, ParticipationStatus.CONFIRMED)));

        Report full = service.decline(ALPHA, waiting.getId(), opA.getId(), PLAYER_A);

        assertThat(full.getName()).isEqualTo("SYN Report");
        assertThat(full.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(full.getTeam()).hasSize(2);
    }

    // ---- debriefs of operatives ----

    @Test
    void theCommanderDebriefsAConfirmedOperative() {
        Report stored = stored(report(member(opA, ParticipationStatus.CONFIRMED)));

        Report result = service.debrief(ALPHA, stored.getId(), opA.getId(), "  SYN debrief  ", OutcomeLevel.GOOD,
                COMMANDER);

        OperativeReportDebrief member = result.member(opA.getId()).orElseThrow();
        assertThat(member.getDescription()).isEqualTo("SYN debrief");
        assertThat(member.getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getData()).isEqualTo("Debriefed operative " + opA.getId());
        assertThat(entry.getCreator()).isEqualTo(COMMANDER_ID);
    }

    @Test
    void debriefsNeedAConfirmedOperativeATextAndASuccess() {
        Report stored = stored(report(member(opA, ParticipationStatus.TENTATIVE),
                member(opA2, ParticipationStatus.CONFIRMED)));
        String field = "team[" + opA.getId() + "]";
        String field2 = "team[" + opA2.getId() + "]";

        assertThat(violations(() -> service.debrief(ALPHA, stored.getId(), opA.getId(), null, null, COMMANDER)))
                .containsExactly(tuple(field + ".operative", Violation.NOT_A_PARTICIPANT),
                        tuple(field + ".description", Violation.REQUIRED),
                        tuple(field + ".success", Violation.REQUIRED));
        assertThat(violations(() -> service.debrief(ALPHA, stored.getId(), opA2.getId(), " ", OutcomeLevel.FAILED,
                COMMANDER))).containsExactly(tuple(field2 + ".description", Violation.REQUIRED));
        assertThat(violations(() -> service.debrief(ALPHA, stored.getId(), opA2.getId(), "x".repeat(5001),
                OutcomeLevel.FAILED, COMMANDER))).containsExactly(tuple(field2 + ".description", Violation.LENGTH));
        assertThat(violations(() -> service.debrief(ALPHA, stored.getId(), opB.getId(), "SYN", OutcomeLevel.GOOD,
                COMMANDER))).containsExactly(tuple("operative", Violation.NOT_A_PARTICIPANT));
        assertThatThrownBy(() -> service.debrief(ALPHA, stored.getId(), opA2.getId(), "SYN", OutcomeLevel.GOOD,
                PLAYER_A)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.debrief(BETA, stored.getId(), opA2.getId(), "SYN", OutcomeLevel.GOOD,
                COMMANDER)).isInstanceOf(ReportNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- helpers ----

    private static List<Tuple> violations(final Runnable call) {
        try {
            call.run();
        } catch (InvalidReportException exception) {
            return exception.violationCodes().stream().map(v -> tuple(v.field(), v.code())).toList();
        }
        throw new AssertionError("InvalidReportException expected");
    }

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entry.capture());
        // A change of a registration also writes entries of the operative and of the profile; this is the one of the
        // report, the entry that the persistence port received with the change before ADR-053.
        return entry.getAllValues().stream().filter(found -> found.getOwnerType() == HistoryOwnerType.REPORT)
                .findFirst().orElseThrow();
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEvent() {
        Report created = service.create(report(), " SYN text ", COMMANDER);

        ReportEvent event = EventAsserts.assertEvent(events.single(ReportEvent.class), DcisChange.CREATED,
                COMMANDER_ID, " SYN text ", HistoryEntries.change(HistoryOwner.of(created), HistoryAction.CREATED));
        assertThat(event.report()).isEqualTo(created);
    }

    @Test
    void updatePublishesAnUpdatedEvent() {
        Report stored = stored(report());

        Report updated = service.update(ALPHA, stored.getId(),
                report().toBuilder().version(stored.getVersion()).name("SYN Renamed").build(), null, COMMANDER);

        ReportEvent event = EventAsserts.assertEvent(events.single(ReportEvent.class), DcisChange.UPDATED,
                COMMANDER_ID, null, HistoryEntries.change(HistoryOwner.of(updated), HistoryAction.MODIFIED));
        assertThat(event.report()).isEqualTo(updated);
    }

    @Test
    void deletePublishesADeletedEventAndRestoreAnUpdatedEvent() {
        Report active = stored(report());

        service.delete(ALPHA, active.getId(), COMMANDER);

        ReportEvent deleted = EventAsserts.assertEvent(events.single(ReportEvent.class), DcisChange.DELETED,
                COMMANDER_ID, null, HistoryEntries.change(HistoryOwner.of(active), HistoryAction.DELETED));
        assertThat(deleted.report().isDeleted()).isTrue();

        stored(deleted.report());
        service.restore(ALPHA, active.getId(), JUDGE);

        assertThat(events.history(ReportEvent.class)).hasSize(2);
        ReportEvent restored = EventAsserts.assertEvent(events.history(ReportEvent.class).getLast(),
                DcisChange.UPDATED, JUDGE_ID, null,
                HistoryEntries.change(HistoryOwner.of(active), HistoryAction.RESTORED));
        assertThat(restored.report().isDeleted()).isFalse();
    }

    @Test
    void registeringPublishesARegistrationChangedEventWithTheEntriesOfReportOperativeAndProfile() {
        Report stored = stored(report());
        when(historyPersistence.append(any())).thenAnswer(call -> call.getArgument(0));

        service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        ReportEvent event = EventAsserts.assertEvent(events.single(ReportEvent.class),
                DcisChange.REGISTRATION_CHANGED, PLAYER_A_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.REGISTERED, opA.getId(),
                        PLAYER_A_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.report().member(opA.getId())).isPresent();
        assertThat(events.entries).extracting(HistoryEntry::getOwnerType).containsExactly(
                HistoryOwnerType.REPORT, HistoryOwnerType.OPERATIVE, HistoryOwnerType.USER_PROFILE);
        assertThat(events.entries).extracting(HistoryEntry::getData).containsExactly(
                "Registered operative " + opA.getId(), "Registered for report " + stored.getId(),
                "Registered operative " + opA.getId() + " for report " + stored.getId());
    }

    @Test
    void confirmingAndApprovingPublishRegistrationChangedEventsWithTheirOwnActions() {
        Report tentative = stored(report(member(opA, ParticipationStatus.TENTATIVE)));

        service.confirm(ALPHA, tentative.getId(), opA.getId(), false, COMMANDER);

        EventAsserts.assertEvent(events.single(ReportEvent.class), DcisChange.REGISTRATION_CHANGED, COMMANDER_ID,
                null, HistoryEntries.registration(HistoryOwner.of(tentative), HistoryAction.CONFIRMED, opA.getId(),
                        COMMANDER_ID).toArray(new EventHistoryEntry[0]));

        // The owner consents, the commander has not yet: the registration is approved, not confirmed.
        Report waiting = stored(report().toBuilder().team(List.of(
                OperativeReportDebrief.registered(opA.getId(), false, false))).build());
        service.confirm(ALPHA, waiting.getId(), opA.getId(), false, PLAYER_A);

        assertThat(events.history(ReportEvent.class)).hasSize(2);
        ReportEvent approved = EventAsserts.assertEvent(events.history(ReportEvent.class).getLast(),
                DcisChange.REGISTRATION_CHANGED, PLAYER_A_ID, null,
                HistoryEntries.registration(HistoryOwner.of(waiting), HistoryAction.APPROVED, opA.getId(),
                        PLAYER_A_ID).toArray(new EventHistoryEntry[0]));
        assertThat(approved.report().member(opA.getId()).orElseThrow().getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void decliningPublishesARegistrationChangedEvent() {
        Report stored = stored(report(member(opA, ParticipationStatus.CONFIRMED)));

        service.decline(ALPHA, stored.getId(), opA.getId(), COMMANDER);

        ReportEvent event = EventAsserts.assertEvent(events.single(ReportEvent.class),
                DcisChange.REGISTRATION_CHANGED, COMMANDER_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.DECLINED, opA.getId(),
                        COMMANDER_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.report().member(opA.getId()).orElseThrow().getStatus())
                .isEqualTo(ParticipationStatus.DECLINED);
    }

    @Test
    void unregisteringPublishesARegistrationChangedEvent() {
        Report stored = stored(report(member(opA, ParticipationStatus.TENTATIVE)));

        service.unregister(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        ReportEvent event = EventAsserts.assertEvent(events.single(ReportEvent.class),
                DcisChange.REGISTRATION_CHANGED, PLAYER_A_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.UNREGISTERED, opA.getId(),
                        PLAYER_A_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.report().member(opA.getId())).isEmpty();
    }

    @Test
    void debriefingPublishesARegistrationChangedEventWithTheEntryOfTheReportOnly() {
        Report stored = stored(report(member(opA, ParticipationStatus.CONFIRMED)));

        service.debrief(ALPHA, stored.getId(), opA.getId(), "SYN debrief", OutcomeLevel.GOOD, COMMANDER);

        ReportEvent event = EventAsserts.assertEvent(events.single(ReportEvent.class),
                DcisChange.REGISTRATION_CHANGED, COMMANDER_ID, null,
                HistoryEntries.participation(HistoryOwner.of(stored), HistoryAction.DEBRIEFED, opA.getId()));
        assertThat(event.report().member(opA.getId()).orElseThrow().getDescription()).isEqualTo("SYN debrief");
    }

    @Test
    void useCasesThatChangeNothingPublishNoEvent() {
        Report confirmed = stored(report(member(opA, ParticipationStatus.CONFIRMED)));
        Report deleted = stored(report().delete(CLOCK));

        service.confirm(ALPHA, confirmed.getId(), opA.getId(), false, COMMANDER);
        service.restore(ALPHA, confirmed.getId(), COMMANDER);
        service.delete(ALPHA, deleted.getId(), COMMANDER);

        assertThat(events.all).isEmpty();
    }

    private Operative known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
        return operative;
    }

    private Report stored(final Report value) {
        reportStore.put(value.getId(), value);
        return value;
    }

    private NoteToOperatives stored(final NoteToOperatives value) {
        noteStore.put(value.getId(), value);
        return value;
    }

    private static OperativeReportDebrief member(final Operative operative, final ParticipationStatus status) {
        return OperativeReportDebrief.tentative(operative.getId()).withStatus(status);
    }

    private static NoteToOperatives note(final java.time.OffsetDateTime publishDate, final String... factions) {
        return NoteToOperatives.builder()
                .id(UUID.randomUUID())
                .name("SYN Note")
                .description("Synthetic note.")
                .internalNote("SYN internal")
                .publishDate(publishDate)
                .start(publishDate)
                .factions(List.of(factions))
                .build();
    }

    private static Report report(final OperativeReportDebrief... team) {
        return Report.builder()
                .id(UUID.randomUUID())
                .version(5)
                .created(EARLIER)
                .modified(EARLIER)
                .name("SYN Report")
                .commander(COMMANDER_ID).commanderName("SYN Commander")
                .faction(ALPHA)
                .date(LATER)
                .success(OutcomeLevel.SUCCESS)
                .team(List.of(team))
                .build();
    }
}
