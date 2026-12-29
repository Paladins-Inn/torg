/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidReportException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.BriefingPolicy;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportPolicy;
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

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.LATER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.OTHER_COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.operative;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The mutual approval of registrations of briefings and reports: the owner of the operative and the commander each
 * consent, {@code JUDGE} and {@code ADMIN} confirm at once, {@code ORGA} never confirms. Every change of a registration
 * also writes {@code private} entries in the histories of the operative and of the profile of the acting user
 * (ADR-053).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RegistrationApprovalServiceTest {
    /** A commander who is also the handler of an operative. */
    private static final OperativeCaller COMMANDING_OWNER = COMMANDER;

    @Mock
    private BriefingPersistencePort briefings;
    @Mock
    private ReportPersistencePort reports;
    @Mock
    private MissionPersistencePort missions;
    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private DebriefPersistencePort debriefs;
    @Mock
    private NoteToOperativesPersistencePort notes;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private OperativePortraitPort images;
    @Mock
    private ImageReferencePort references;

    private final Map<UUID, Briefing> briefingStore = new HashMap<>();
    private final Map<UUID, Report> reportStore = new HashMap<>();
    private final Map<UUID, Operative> operativeStore = new HashMap<>();

    private BriefingService briefingService;
    private ReportService reportService;
    private Mission published;
    private Operative opA;
    private Operative opB;
    private Operative opOfCommander;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ArbitrationFixtures.RecordingEvents events = ServiceFixtures.events(historyPersistence);
        briefingService = new BriefingService(briefings, missions, operatives, debriefs, CATALOG, new BriefingPolicy(),
                events, CLOCK, () -> Campaign.START);
        reportService = new ReportService(reports, notes, operatives, CATALOG, new ReportPolicy(), events, CLOCK,
                new TitleImages(images, references), () -> Campaign.START);
        when(briefings.findById(any())).thenAnswer(call -> Optional.ofNullable(briefingStore.get(call.getArgument(0))));
        when(briefings.save(any())).thenAnswer(call -> call.getArgument(0));
        when(reports.findById(any())).thenAnswer(call -> Optional.ofNullable(reportStore.get(call.getArgument(0))));
        when(reports.save(any())).thenAnswer(call -> call.getArgument(0));
        when(historyPersistence.append(any())).thenAnswer(call -> call.getArgument(0));
        when(missions.findById(any())).thenAnswer(call -> Optional.of(published));
        when(operatives.findById(any()))
                .thenAnswer(call -> Optional.ofNullable(operativeStore.get(call.getArgument(0))));
        when(operatives.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(operativeStore::get).filter(Objects::nonNull).toList());
        when(operatives.findByOwner(any(UUID.class))).thenAnswer(call -> operativeStore.values().stream()
                .filter(found -> call.getArgument(0).equals(found.getOwner())).toList());

        published = Mission.builder().id(UUID.randomUUID()).name("SYN Mission").published(true)
                .factions(List.of(ALPHA, BETA)).start(EARLIER).build();
        opA = known(operative(PLAYER_A_ID, ALPHA));
        opB = known(operative(PLAYER_B_ID, BETA));
        opOfCommander = known(operative(COMMANDER_ID, ALPHA));
    }

    // ---- briefings: register ----

    @Test
    void whoeverRegistersGivesTheConsentOfTheOwnSide() {
        Briefing stored = storedBriefing();

        assertThat(consents(briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, true, false);
        assertThat(consents(briefingService.register(ALPHA, stored.getId(), opA.getId(), COMMANDER), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(consents(briefingService.register(ALPHA, stored.getId(), opA.getId(), ORGA), opA))
                .as("a third party gives no consent").containsExactly(ParticipationStatus.TENTATIVE, false, false);
        assertThat(consents(briefingService.register(ALPHA, stored.getId(), opA.getId(), JUDGE), opA))
                .as("a judge who registers is a third party").containsExactly(ParticipationStatus.TENTATIVE, false,
                        false);
    }

    @Test
    void theCommanderWhoRegistersTheOwnOperativeConfirmsItAtOnce() {
        Briefing stored = storedBriefing();

        Briefing result = briefingService.register(ALPHA, stored.getId(), opOfCommander.getId(), COMMANDING_OWNER);

        assertThat(consents(result, opOfCommander)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void theCommanderGivesNoConsentAcrossFactionsByRegistering() {
        Briefing stored = storedBriefing();

        Briefing result = briefingService.register(ALPHA, stored.getId(), opB.getId(), COMMANDER);

        assertThat(consents(result, opB)).containsExactly(ParticipationStatus.TENTATIVE, false, false);
    }

    // ---- briefings: confirm ----

    @Test
    void theOwnerConfirmsARegistrationOfTheCommander() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), false, true));

        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, COMMANDER))
                .as("nobody confirms the own registration").isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, ORGA))
                .as("orga never confirms").isInstanceOf(OperativeAccessDeniedException.class);

        Briefing result = briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_A);

        assertThat(consents(result, opA)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(savedBriefingEntry().getData()).isEqualTo("Confirmed operative " + opA.getId());
    }

    @Test
    void aRegistrationOfAThirdPartyNeedsBothSides() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), false, false));

        Briefing approved = briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_A);
        assertThat(consents(approved, opA)).containsExactly(ParticipationStatus.TENTATIVE, true, false);
        assertThat(savedBriefingEntry().getData()).isEqualTo("Approved operative " + opA.getId());
        briefingStore.put(approved.getId(), approved);

        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_A))
                .as("the owner consented already").isInstanceOf(OperativeAccessDeniedException.class);
        Briefing confirmed = briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, COMMANDER);
        assertThat(consents(confirmed, opA)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void judgesAndAdminsConfirmAtOnceAlsoAcrossFactionsWithTheAcknowledgement() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opB.getId(), false, false));

        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opB.getId(), false, false, ADMIN))
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.FACTION_MISMATCH));
        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opB.getId(), true, false, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(briefings, never()).save(any());

        assertThat(consents(briefingService.confirm(ALPHA, stored.getId(), opB.getId(), true, false, ADMIN), opB))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(briefingService.confirm(ALPHA, stored.getId(), opB.getId(), true, false, JUDGE), opB))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void theOwnerConfirmsAcrossFactionsOnlyWithTheAcknowledgement() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opB.getId(), false, false));

        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opB.getId(), false, false, PLAYER_B))
                .isInstanceOf(InvalidBriefingException.class);

        assertThat(consents(briefingService.confirm(ALPHA, stored.getId(), opB.getId(), true, false, PLAYER_B), opB))
                .containsExactly(ParticipationStatus.TENTATIVE, true, false);
    }

    @Test
    void theSidesOfAConfirmedRegistrationConfirmingAgainChangeNothing() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), true, true));

        assertThat(briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_A)).isSameAs(stored);
        assertThat(briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, COMMANDER)).isSameAs(stored);
        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(briefings, never()).save(any());
    }

    @Test
    void aConsentThatLeavesTheRegistrationTentativeNeedsNoOpenPlace() {
        Briefing full = storedBriefing(1, 0, OperativeParticipant.registered(opOfCommander.getId(), true, true),
                OperativeParticipant.registered(opA.getId(), false, false));

        Briefing approved = briefingService.confirm(ALPHA, full.getId(), opA.getId(), false, false, PLAYER_A);

        assertThat(consents(approved, opA)).containsExactly(ParticipationStatus.TENTATIVE, true, false);
    }

    // ---- briefings: decline ----

    @Test
    void theOwnerDeclinesARegistrationThatWaitsForTheOwner() {
        Briefing byCommander = storedBriefing(OperativeParticipant.registered(opA.getId(), false, true));
        Briefing byOwner = storedBriefing(OperativeParticipant.registered(opA.getId(), true, false));

        assertThatThrownBy(() -> briefingService.decline(ALPHA, byOwner.getId(), opA.getId(), PLAYER_A))
                .as("the owner who consented removes the registration instead")
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> briefingService.decline(ALPHA, byOwner.getId(), opA.getId(), ORGA))
                .as("orga never declines").isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> briefingService.decline(ALPHA, byOwner.getId(), opA.getId(), PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);

        assertThat(briefingService.decline(ALPHA, byCommander.getId(), opA.getId(), PLAYER_A)
                .participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.DECLINED);
        assertThat(briefingService.decline(ALPHA, byOwner.getId(), opA.getId(), JUDGE)
                .participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.DECLINED);
    }

    @Test
    void aDeclineTakesBackBothConsents() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), false, true));

        Briefing declined = briefingService.decline(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(consents(declined, opA)).containsExactly(ParticipationStatus.DECLINED, false, false);
    }

    @Test
    void theOwnerCanNotConfirmADeclineAwayEvenWithAStaleConsentOfTheCommander() {
        Briefing stale = storedBriefing(OperativeParticipant.registered(opA.getId(), false, true)
                .withStatus(ParticipationStatus.DECLINED));

        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stale.getId(), opA.getId(), false, false, PLAYER_A))
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.REGISTRATION_BLOCKED));
        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stale.getId(), opA.getId(), false, false, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(briefings, never()).save(any());
    }

    @Test
    void theCommanderLiftsADeclineWithoutTheOldConsentOfTheOwner() {
        // a declined row of the former model still carries the consent of the owner
        Briefing declined = storedBriefing(OperativeParticipant.tentative(opA.getId())
                .withStatus(ParticipationStatus.DECLINED));

        assertThat(consents(briefingService.confirm(ALPHA, declined.getId(), opA.getId(), false, true, COMMANDER), opA))
                .as("the owner consents anew").containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(consents(briefingService.confirm(ALPHA, declined.getId(), opA.getId(), false, true, JUDGE), opA))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    /** A decline that the page did not show is not lifted by a confirmation (ADR-056). */
    @Test
    void nobodyLiftsADeclineUnseenAndNobodyConfirmsAgainstAnUnseenState() {
        Briefing declinedBriefing = storedBriefing(OperativeParticipant.registered(opA.getId(), true, true).declined());
        Report declinedReport = storedReport(OperativeReportDebrief.registered(opA.getId(), true, true).declined());

        for (OperativeCaller caller : List.of(COMMANDER, JUDGE)) {
            assertThatThrownBy(() -> briefingService.confirm(ALPHA, declinedBriefing.getId(), opA.getId(), false,
                    false, caller)).isInstanceOf(ConcurrentChangeException.class);
            assertThatThrownBy(() -> reportService.confirm(ALPHA, declinedReport.getId(), opA.getId(), false, false,
                    caller)).isInstanceOf(ConcurrentChangeException.class);
        }
        verify(briefings, never()).save(any());
        verify(reports, never()).save(any());
    }

    @Test
    void anOwnerWhoIsTheCommanderOrAJudgeLiftsTheDeclineOfTheOwnOperative() {
        Operative opOfJudge = known(operative(JUDGE_ID, ALPHA));
        Briefing briefing = storedBriefing(
                OperativeParticipant.registered(opOfCommander.getId(), true, true).declined(),
                OperativeParticipant.registered(opOfJudge.getId(), true, true).declined());
        Report report = storedReport(OperativeReportDebrief.registered(opOfCommander.getId(), true, true).declined(),
                OperativeReportDebrief.registered(opOfJudge.getId(), true, true).declined());

        assertThat(consents(briefingService.confirm(ALPHA, briefing.getId(), opOfCommander.getId(), false, true,
                COMMANDING_OWNER), opOfCommander)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(briefingService.confirm(ALPHA, briefing.getId(), opOfJudge.getId(), false, true, JUDGE),
                opOfJudge)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(reportService.confirm(ALPHA, report.getId(), opOfCommander.getId(), false, true,
                COMMANDING_OWNER), opOfCommander)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(reportService.confirm(ALPHA, report.getId(), opOfJudge.getId(), false, true, JUDGE),
                opOfJudge)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    // ---- briefings: add ----

    @Test
    void theAddOfTheCommanderDoesNotConfirmWithoutTheConsentOfTheOwner() {
        Briefing fresh = storedBriefing(5, 1);
        Briefing byThirdParty = storedBriefing(5, 1, OperativeParticipant.registered(opA.getId(), false, false));

        Briefing added = briefingService.add(ALPHA, fresh.getId(), opA.getId(), false, COMMANDER);
        Briefing consented = briefingService.add(ALPHA, byThirdParty.getId(), opA.getId(), false, COMMANDER);

        for (Briefing result : List.of(added, consented)) {
            assertThat(consents(result, opA)).containsExactly(ParticipationStatus.TENTATIVE, false, true);
            assertThat(result.getReservedPlaces()).as("the reserved place is used up at once").isZero();
            assertThat(result.confirmedCount()).isZero();
        }
    }

    @Test
    void theAddOfTheCommanderConfirmsWithTheConsentOfTheOwner() {
        Briefing byOwner = storedBriefing(5, 1, OperativeParticipant.tentative(opA.getId()));
        Briefing empty = storedBriefing(5, 1);

        assertThat(consents(briefingService.add(ALPHA, byOwner.getId(), opA.getId(), false, COMMANDER), opA))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(briefingService.add(ALPHA, empty.getId(), opOfCommander.getId(), false, COMMANDING_OWNER),
                opOfCommander)).as("the commander owns the operative")
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void theCommanderAddsNothingTwice() {
        Briefing byCommander = storedBriefing(5, 1, OperativeParticipant.registered(opA.getId(), false, true));

        assertThat(briefingService.add(ALPHA, byCommander.getId(), opA.getId(), false, COMMANDER))
                .isSameAs(byCommander);
        verify(briefings, never()).save(any());
    }

    @Test
    void onlyTheCommanderAndJudgesAndAdminsOfTheFactionAdd() {
        Briefing stored = storedBriefing(5, 1);

        for (OperativeCaller caller : List.of(ORGA, PLAYER_A, OTHER_COMMANDER)) {
            assertThatThrownBy(() -> briefingService.add(ALPHA, stored.getId(), opA.getId(), false, caller))
                    .as("%s may not add", caller.logId()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThatThrownBy(() -> briefingService.add(ALPHA, stored.getId(), opB.getId(), false, JUDGE))
                .as("across factions the add needs the acknowledgement of the mismatch")
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.FACTION_MISMATCH));
        verify(briefings, never()).save(any());

        assertThat(consents(briefingService.add(ALPHA, stored.getId(), opA.getId(), false, ADMIN), opA))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(briefingService.add(ALPHA, stored.getId(), opB.getId(), true, JUDGE), opB))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void theCommanderAddsAnOperativeOfAnotherFactionOnlyWithTheAcknowledgement() {
        Operative opOfCommanderInBeta = known(operative(COMMANDER_ID, BETA));
        Briefing stored = storedBriefing(5, 1);
        Briefing byOwner = storedBriefing(5, 1, OperativeParticipant.tentative(opB.getId()));

        assertThatThrownBy(() -> briefingService.add(ALPHA, stored.getId(), opB.getId(), false, COMMANDER))
                .isInstanceOf(InvalidBriefingException.class);
        assertThat(consents(briefingService.add(ALPHA, stored.getId(), opB.getId(), true, COMMANDER), opB))
                .containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(consents(briefingService.add(ALPHA, byOwner.getId(), opB.getId(), true, COMMANDER), opB))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(briefingService.add(ALPHA, stored.getId(), opOfCommanderInBeta.getId(), true,
                COMMANDING_OWNER), opOfCommanderInBeta)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void aJudgeWhoCommandsTheBriefingConfirmsAtOnceWhenAdding() {
        OperativeCaller commandingJudge = new OperativeCaller("test-judge-commander", Set.of("JUDGE", "COMMANDER"),
                COMMANDER_ID);
        Briefing byCommander = storedBriefing(5, 1, OperativeParticipant.registered(opA.getId(), false, true));

        assertThat(consents(briefingService.add(ALPHA, byCommander.getId(), opA.getId(), false, commandingJudge), opA))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void confirmingAConfirmedRegistrationOfAnotherFactionNeedsNoAcknowledgement() {
        Briefing briefing = storedBriefing(OperativeParticipant.registered(opB.getId(), true, true));
        Report report = storedReport(OperativeReportDebrief.registered(opB.getId(), true, true));

        assertThat(briefingService.confirm(ALPHA, briefing.getId(), opB.getId(), false, false, COMMANDER)).isSameAs(briefing);
        assertThat(reportService.confirm(ALPHA, report.getId(), opB.getId(), false, false, PLAYER_B)).isSameAs(report);
        verify(briefings, never()).save(any());
        verify(reports, never()).save(any());
    }

    @Test
    void anOrgaCanNotLiftADecline() {
        Briefing briefing = storedBriefing(OperativeParticipant.registered(opA.getId(), true, false).declined());
        Report report = storedReport(OperativeReportDebrief.registered(opA.getId(), true, false).declined());

        assertThat(briefingService.mayRegister(ALPHA, briefing.getId(), opA.getId(), ORGA)).isFalse();
        assertThat(reportService.mayRegister(ALPHA, report.getId(), opA.getId(), ORGA)).isFalse();
        assertThatThrownBy(() -> briefingService.register(ALPHA, briefing.getId(), opA.getId(), ORGA))
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.REGISTRATION_BLOCKED));
        assertThatThrownBy(() -> briefingService.unregister(ALPHA, briefing.getId(), opA.getId(), ORGA))
                .isInstanceOf(InvalidBriefingException.class);
        assertThatThrownBy(() -> reportService.register(ALPHA, report.getId(), opA.getId(), ORGA))
                .isInstanceOfSatisfying(InvalidReportException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.REGISTRATION_BLOCKED));
        assertThatThrownBy(() -> reportService.unregister(ALPHA, report.getId(), opA.getId(), ORGA))
                .isInstanceOf(InvalidReportException.class);
        verify(briefings, never()).save(any());
        verify(reports, never()).save(any());

        // The commander, a judge, and an admin lift it.
        assertThat(briefingService.mayRegister(ALPHA, briefing.getId(), opA.getId(), JUDGE)).isTrue();
        assertThat(reportService.mayRegister(ALPHA, report.getId(), opA.getId(), COMMANDER)).isTrue();
        assertThat(consents(briefingService.register(ALPHA, briefing.getId(), opA.getId(), ADMIN), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, false, false);
        assertThat(reportService.unregister(ALPHA, report.getId(), opA.getId(), JUDGE).member(opA.getId())).isEmpty();
    }

    // ---- briefings: reset ----

    @Test
    void aChangeOfTheFactionTakesTheConsentOfTheCommanderAndKeepsTheConsentOfTheOwner() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), true, true));
        Briefing changes = Briefing.builder().faction(BETA).date(LATER).location("SYN location").build();

        Briefing updated = briefingService.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(consents(updated, opA)).containsExactly(ParticipationStatus.TENTATIVE, true, false);
    }

    @Test
    void aChangeOfTheFactionKeepsTheConsentsOfTentativeAndDeclinedRegistrations() {
        // The consents stay, by decision of the user (2026-12-23): only confirmed registrations become tentative.
        Operative opA3 = known(operative(PLAYER_A_ID, ALPHA));
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), false, true),
                OperativeParticipant.registered(opA3.getId(), false, true).withStatus(ParticipationStatus.DECLINED));
        Briefing changes = Briefing.builder().faction(BETA).date(LATER).location("SYN location").build();

        Briefing updated = briefingService.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(consents(updated, opA)).containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(consents(updated, opA3)).containsExactly(ParticipationStatus.DECLINED, false, true);
    }

    // ---- briefings: history of the operative and of the acting profile ----

    @Test
    void everyChangeOfARegistrationWritesPrivateEntriesOfTheOperativeAndOfTheActor() {
        Briefing stored = storedBriefing(5, 1);
        UUID id = stored.getId();

        briefingService.register(ALPHA, id, opA.getId(), PLAYER_A);
        briefingStore.put(id, stored.withParticipant(OperativeParticipant.tentative(opA.getId()), CLOCK));
        briefingService.confirm(ALPHA, id, opA.getId(), false, false, COMMANDER);
        briefingService.decline(ALPHA, id, opA.getId(), COMMANDER);
        briefingService.unregister(ALPHA, id, opA.getId(), PLAYER_A);
        briefingStore.put(id, stored);
        briefingService.add(ALPHA, id, opA.getId(), false, COMMANDER);
        briefingStore.put(id, stored.withParticipant(OperativeParticipant.registered(opA.getId(), false, false),
                CLOCK));
        briefingService.confirm(ALPHA, id, opA.getId(), false, false, PLAYER_A);

        assertThat(appended()).extracting(HistoryEntry::getOwnerType, HistoryEntry::getOwnerId,
                        HistoryEntry::getCreator, HistoryEntry::getType, HistoryEntry::getData)
                .containsExactly(
                        tuple(HistoryOwnerType.OPERATIVE, opA.getId(), PLAYER_A_ID, HistoryType.PRIVATE,
                                "Registered for briefing " + id),
                        tuple(HistoryOwnerType.USER_PROFILE, PLAYER_A_ID, PLAYER_A_ID, HistoryType.PRIVATE,
                                "Registered operative " + opA.getId() + " for briefing " + id),
                        tuple(HistoryOwnerType.OPERATIVE, opA.getId(), COMMANDER_ID, HistoryType.PRIVATE,
                                "Confirmed the registration for briefing " + id),
                        tuple(HistoryOwnerType.USER_PROFILE, COMMANDER_ID, COMMANDER_ID, HistoryType.PRIVATE,
                                "Confirmed the registration of operative " + opA.getId() + " for briefing " + id),
                        tuple(HistoryOwnerType.OPERATIVE, opA.getId(), COMMANDER_ID, HistoryType.PRIVATE,
                                "Declined the registration for briefing " + id),
                        tuple(HistoryOwnerType.USER_PROFILE, COMMANDER_ID, COMMANDER_ID, HistoryType.PRIVATE,
                                "Declined the registration of operative " + opA.getId() + " for briefing " + id),
                        tuple(HistoryOwnerType.OPERATIVE, opA.getId(), PLAYER_A_ID, HistoryType.PRIVATE,
                                "Unregistered from briefing " + id),
                        tuple(HistoryOwnerType.USER_PROFILE, PLAYER_A_ID, PLAYER_A_ID, HistoryType.PRIVATE,
                                "Unregistered operative " + opA.getId() + " from briefing " + id),
                        tuple(HistoryOwnerType.OPERATIVE, opA.getId(), COMMANDER_ID, HistoryType.PRIVATE,
                                "Added to briefing " + id),
                        tuple(HistoryOwnerType.USER_PROFILE, COMMANDER_ID, COMMANDER_ID, HistoryType.PRIVATE,
                                "Added operative " + opA.getId() + " to briefing " + id),
                        tuple(HistoryOwnerType.OPERATIVE, opA.getId(), PLAYER_A_ID, HistoryType.PRIVATE,
                                "Approved the registration for briefing " + id),
                        tuple(HistoryOwnerType.USER_PROFILE, PLAYER_A_ID, PLAYER_A_ID, HistoryType.PRIVATE,
                                "Approved the registration of operative " + opA.getId() + " for briefing " + id));
    }

    @Test
    void theEntryOfTheOperativeNamesWhoActedAlsoACommander() {
        Briefing stored = storedBriefing(OperativeParticipant.tentative(opA.getId()));

        briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, COMMANDER);

        // The owner reads the private entries of the operative and sees who acted (decision of the user, 2026-12-23).
        assertThat(appended()).extracting(HistoryEntry::getOwnerType, HistoryEntry::getOwnerId,
                        HistoryEntry::getCreator)
                .containsExactly(tuple(HistoryOwnerType.OPERATIVE, opA.getId(), COMMANDER_ID),
                        tuple(HistoryOwnerType.USER_PROFILE, COMMANDER_ID, COMMANDER_ID));
    }

    @Test
    void aCallerWithoutProfileWritesOnlyTheEntryOfTheOperative() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), false, false));
        OperativeCaller judgeWithoutProfile = new OperativeCaller("test-judge", Set.of("JUDGE"));

        briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, judgeWithoutProfile);

        assertThat(appended()).extracting(HistoryEntry::getOwnerType, HistoryEntry::getCreator)
                .containsExactly(tuple(HistoryOwnerType.OPERATIVE, null));
    }

    @Test
    void aDeniedChangeWritesNoEntry() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), true, false));

        assertThatThrownBy(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);

        verify(historyPersistence, never()).append(any());
    }

    // ---- reports ----

    @Test
    void reportRegistrationsFollowTheSameConsents() {
        Report stored = storedReport();

        assertThat(consents(reportService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, true, false);
        assertThat(consents(reportService.register(ALPHA, stored.getId(), opA.getId(), COMMANDER), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(consents(reportService.register(ALPHA, stored.getId(), opB.getId(), COMMANDER), opB))
                .as("no consent of the commander across factions without acknowledgement")
                .containsExactly(ParticipationStatus.TENTATIVE, false, false);
        assertThat(consents(reportService.register(ALPHA, stored.getId(), opOfCommander.getId(), COMMANDING_OWNER),
                opOfCommander)).containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void reportRegistrationsAreConfirmedByTheOtherSideOrAJudgeOrAnAdmin() {
        Report byCommander = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true));
        Report byThirdParty = storedReport(OperativeReportDebrief.registered(opA.getId(), false, false));
        Report crossFaction = storedReport(OperativeReportDebrief.registered(opB.getId(), false, false));

        assertThatThrownBy(() -> reportService.confirm(ALPHA, byCommander.getId(), opA.getId(), false, false, COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> reportService.confirm(ALPHA, byCommander.getId(), opA.getId(), false, false, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(consents(reportService.confirm(ALPHA, byCommander.getId(), opA.getId(), false, false, PLAYER_A), opA))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
        assertThat(consents(reportService.confirm(ALPHA, byThirdParty.getId(), opA.getId(), false, false, COMMANDER), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThatThrownBy(() -> reportService.confirm(ALPHA, crossFaction.getId(), opB.getId(), false, false, JUDGE))
                .isInstanceOf(InvalidReportException.class);
        assertThat(consents(reportService.confirm(ALPHA, crossFaction.getId(), opB.getId(), true, false, JUDGE), opB))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void confirmingAConfirmedReportRegistrationAgainChangesNothing() {
        Report stored = storedReport(OperativeReportDebrief.registered(opA.getId(), true, true));

        assertThat(reportService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_A)).isSameAs(stored);
        assertThatThrownBy(() -> reportService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_B))
                .as("no party and no reader: like a missing report").isInstanceOf(ReportNotFoundException.class);
        assertThatThrownBy(() -> reportService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, ORGA))
                .as("a reader who is no party").isInstanceOf(OperativeAccessDeniedException.class);
        verify(reports, never()).save(any());
    }

    @Test
    void reportRegistrationsAreDeclinedByTheSidesOrAJudgeOrAnAdminButNotByOrga() {
        Report byCommander = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true));

        assertThatThrownBy(() -> reportService.decline(ALPHA, byCommander.getId(), opA.getId(), ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> reportService.decline(ALPHA, byCommander.getId(), opA.getId(), PLAYER_B))
                .as("no party and no reader: like a missing report").isInstanceOf(ReportNotFoundException.class);

        assertThat(reportService.decline(ALPHA, byCommander.getId(), opA.getId(), PLAYER_A).member(opA.getId()))
                .get().extracting(OperativeReportDebrief::getStatus).isEqualTo(ParticipationStatus.DECLINED);
        assertThat(savedReportEntry().getData()).isEqualTo("Declined operative " + opA.getId());
        assertThat(appended()).extracting(HistoryEntry::getOwnerType, HistoryEntry::getData)
                .containsExactly(tuple(HistoryOwnerType.OPERATIVE, "Declined the registration for report "
                                + byCommander.getId()),
                        tuple(HistoryOwnerType.USER_PROFILE, "Declined the registration of operative " + opA.getId()
                                + " for report " + byCommander.getId()));
    }

    @Test
    void aReportDeclineTakesBackBothConsentsAndOnlyTheCommanderOrAJudgeOrAnAdminLiftsIt() {
        Report byCommander = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true));
        Report stale = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true)
                .withStatus(ParticipationStatus.DECLINED));
        Report legacy = storedReport(OperativeReportDebrief.tentative(opA.getId())
                .withStatus(ParticipationStatus.DECLINED));

        assertThat(consents(reportService.decline(ALPHA, byCommander.getId(), opA.getId(), PLAYER_A), opA))
                .containsExactly(ParticipationStatus.DECLINED, false, false);
        assertThatThrownBy(() -> reportService.confirm(ALPHA, stale.getId(), opA.getId(), false, false, PLAYER_A))
                .isInstanceOfSatisfying(InvalidReportException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.REGISTRATION_BLOCKED));
        assertThat(consents(reportService.confirm(ALPHA, legacy.getId(), opA.getId(), false, true, COMMANDER), opA))
                .containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(consents(reportService.confirm(ALPHA, legacy.getId(), opA.getId(), false, true, ADMIN), opA))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
    }

    @Test
    void aChangeOfTheFactionOfAReportKeepsTheConsentsOfTentativeRegistrations() {
        // The consents stay, by decision of the user (2026-12-23): only confirmed registrations become tentative.
        Report stored = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true));
        Report changes = stored.toBuilder().clearTeam().faction(BETA).build();

        Report updated = reportService.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(consents(updated, opA)).containsExactly(ParticipationStatus.TENTATIVE, false, true);
    }

    @Test
    void aChangeOfTheFactionOfAReportTakesTheConsentOfTheCommanderAndKeepsTheDebrief() {
        Report stored = storedReport(OperativeReportDebrief.registered(opA.getId(), true, true)
                .withDebrief("SYN text", OutcomeLevel.GOOD));
        Report changes = stored.toBuilder().clearTeam().faction(BETA).build();

        Report updated = reportService.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(consents(updated, opA)).containsExactly(ParticipationStatus.TENTATIVE, true, false);
        assertThat(updated.member(opA.getId())).get().extracting(OperativeReportDebrief::getDescription)
                .isEqualTo("SYN text");
    }

    @Test
    void reportWithdrawalsAndRegistrationsWritePrivateEntries() {
        Report stored = storedReport(OperativeReportDebrief.tentative(opA.getId()));

        reportService.unregister(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(appended()).extracting(HistoryEntry::getOwnerType, HistoryEntry::getType, HistoryEntry::getData)
                .containsExactly(
                        tuple(HistoryOwnerType.OPERATIVE, HistoryType.PRIVATE,
                                "Unregistered from report " + stored.getId()),
                        tuple(HistoryOwnerType.USER_PROFILE, HistoryType.PRIVATE,
                                "Unregistered operative " + opA.getId() + " from report " + stored.getId()));
    }

    @Test
    void theOwnRegistrationsThatWaitForTheOwnerAreListedForTheNarrowPage() {
        Operative opA3 = known(operative(PLAYER_A_ID, ALPHA));
        Operative opA4 = known(operative(PLAYER_A_ID, ALPHA));
        Report stored = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true),
                OperativeReportDebrief.registered(opA3.getId(), true, false),
                OperativeReportDebrief.registered(opA4.getId(), false, true).declined(),
                OperativeReportDebrief.registered(opB.getId(), false, true));
        Report withoutWaiting = storedReport(OperativeReportDebrief.registered(opA.getId(), true, false));
        Report deleted = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true)).delete(CLOCK);
        reportStore.put(deleted.getId(), deleted);

        assertThat(reportService.awaitingOwnerConsent(stored.getId(), ALPHA, PLAYER_A)).containsExactly(opA.getId());
        assertThat(reportService.awaitingOwnerConsent(stored.getId(), null, PLAYER_B)).containsExactly(opB.getId());
        assertThat(reportService.awaitingOwnerConsent(stored.getId(), ALPHA, COMMANDER)).isEmpty();
        assertThat(reportService.awaitingOwnerConsent(stored.getId(), ALPHA, OperativeCaller.anonymous())).isEmpty();
        assertThat(reportService.awaitingOwnerConsent(stored.getId(), BETA, PLAYER_A)).isEmpty();
        assertThat(reportService.awaitingOwnerConsent(withoutWaiting.getId(), ALPHA, PLAYER_A)).isEmpty();
        assertThat(reportService.awaitingOwnerConsent(deleted.getId(), ALPHA, PLAYER_A)).isEmpty();
        assertThat(reportService.awaitingOwnerConsent(UUID.randomUUID(), ALPHA, PLAYER_A)).isEmpty();
    }

    @Test
    void aCallerWhoIsNoPartyAndMayNotReadTheReportGetsTheAnswerOfAMissingReport() {
        Operative opB2 = known(operative(PLAYER_B_ID, ALPHA));
        Report stored = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true),
                OperativeReportDebrief.registered(opB2.getId(), false, true));
        Report withReader = storedReport(OperativeReportDebrief.registered(opA.getId(), false, true),
                OperativeReportDebrief.registered(opB2.getId(), true, true));

        // a stranger to the registration of opA, also for an unknown operative
        assertThatThrownBy(() -> reportService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, PLAYER_B))
                .isInstanceOf(ReportNotFoundException.class);
        assertThatThrownBy(() -> reportService.decline(ALPHA, stored.getId(), UUID.randomUUID(), PLAYER_B))
                .isInstanceOf(ReportNotFoundException.class);
        verify(reports, never()).save(any());

        // the owner of the tentative registration confirms without reading the report
        assertThat(consents(reportService.confirm(ALPHA, stored.getId(), opB2.getId(), false, false, PLAYER_B), opB2))
                .containsExactly(ParticipationStatus.CONFIRMED, true, true);
        // a reader of the report who is no party gets the answer of the rule, not of a missing report
        assertThatThrownBy(() -> reportService.confirm(ALPHA, withReader.getId(), opA.getId(), false, false, PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);
        // the commander and the managers read the report anyway
        assertThatThrownBy(() -> reportService.decline(ALPHA, stored.getId(), opA.getId(), ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void thePickerOffersTheOperativesOfTheOtherFactionsToTheCommanderAndToJudgesAndAdminsOnly() {
        Operative opB2 = known(operative(PLAYER_B_ID, BETA));
        when(operatives.search(eq(ALPHA), any(), any()))
                .thenAnswer(call -> new de.paladinsinn.torg.dcis.application.port.Page<>(List.of(opA), 0, 100, 1));
        when(operatives.search(eq(BETA), any(), any()))
                .thenAnswer(call -> new de.paladinsinn.torg.dcis.application.port.Page<>(List.of(opB, opB2), 0, 100,
                        2));
        Briefing stored = storedBriefing(OperativeParticipant.registered(opB2.getId(), true, true));

        assertThat(briefingService.addableOperatives(stored.getId(), ALPHA, COMMANDER)).containsExactly(opA);
        assertThat(briefingService.addableOperativesOfOtherFactions(stored.getId(), ALPHA, COMMANDER))
                .as("the confirmed operative is no choice").containsExactly(opB);
        assertThat(briefingService.addableOperativesOfOtherFactions(stored.getId(), null, JUDGE)).containsExactly(opB);
        assertThat(briefingService.addableOperativesOfOtherFactions(stored.getId(), ALPHA, ORGA))
                .as("an orga does not add").isEmpty();
        assertThat(briefingService.addableOperatives(stored.getId(), ALPHA, ORGA)).isEmpty();
        assertThat(briefingService.addableOperativesOfOtherFactions(UUID.randomUUID(), ALPHA, COMMANDER)).isEmpty();
    }

    // ---- helpers ----

    private List<HistoryEntry> appended() {
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(historyPersistence, org.mockito.Mockito.atLeast(0)).append(entries.capture());
        // The entries of the operative and of the profile only: those of the briefing and of the report went with
        // the change before ADR-053, and the tests read them in savedBriefingEntry() and savedReportEntry().
        return entries.getAllValues().stream().filter(entry -> entry.getOwnerType() != HistoryOwnerType.BRIEFING
                && entry.getOwnerType() != HistoryOwnerType.REPORT).toList();
    }

    private HistoryEntry appendedFor(final HistoryOwnerType type) {
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entries.capture());
        return entries.getAllValues().stream().filter(entry -> entry.getOwnerType() == type).reduce((a, b) -> b)
                .orElseThrow();
    }

    private HistoryEntry savedBriefingEntry() {
        verify(briefings, org.mockito.Mockito.atLeastOnce()).save(any());
        return appendedFor(HistoryOwnerType.BRIEFING);
    }

    private HistoryEntry savedReportEntry() {
        verify(reports, org.mockito.Mockito.atLeastOnce()).save(any());
        return appendedFor(HistoryOwnerType.REPORT);
    }

    private static List<Object> consents(final Briefing briefing, final Operative operative) {
        OperativeParticipant participant = briefing.participant(operative.getId()).orElseThrow();
        return List.of(participant.getStatus(), participant.isOwnerConsent(), participant.isCommanderConsent());
    }

    private static List<Object> consents(final Report report, final Operative operative) {
        OperativeReportDebrief member = report.member(operative.getId()).orElseThrow();
        return List.of(member.getStatus(), member.isOwnerConsent(), member.isCommanderConsent());
    }

    private Operative known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
        return operative;
    }

    private Briefing storedBriefing(final OperativeParticipant... team) {
        return storedBriefing(5, 0, team);
    }

    private Briefing storedBriefing(final int maxOperatives, final int reservedPlaces,
                                    final OperativeParticipant... team) {
        Briefing briefing = Briefing.builder()
                .id(UUID.randomUUID())
                .version(2)
                .created(EARLIER)
                .modified(EARLIER)
                .mission(published.getId())
                .faction(ALPHA)
                .commander(COMMANDER_ID).commanderName("SYN Commander")
                .date(LATER)
                .location("SYN location")
                .maxOperatives(maxOperatives)
                .reservedPlaces(reservedPlaces)
                .team(List.of(team))
                .build();
        briefingStore.put(briefing.getId(), briefing);
        return briefing;
    }

    private Report storedReport(final OperativeReportDebrief... team) {
        Report report = Report.builder()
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
        reportStore.put(report.getId(), report);
        return report;
    }
}
