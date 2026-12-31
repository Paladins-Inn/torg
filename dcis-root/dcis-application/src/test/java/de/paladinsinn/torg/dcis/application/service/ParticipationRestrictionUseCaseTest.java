/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidReportException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingHandlerBlockPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock;
import de.paladinsinn.torg.dcis.domain.model.BriefingPolicy;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.ParticipationRestrictionPolicy;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportPolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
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
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.LATER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.operative;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The participation restrictions in the use cases of briefings and reports (ADR-056, ADR-060): an inactive user profile,
 * a blacklist in either direction, the arbitration-blocklist, and the handler block of a briefing keep a handler out of
 * the session of the commander and the handlers of the confirmed operatives. Every cause answers with the same
 * violation, and nothing is saved.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ParticipationRestrictionUseCaseTest {
    private static final UUID OTHER_ID = UUID.fromString("00000000-0000-4000-8000-000000000b01");
    private static final UUID ARBITRATION = UUID.fromString("00000000-0000-4000-8000-000000000b02");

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
    private OperativePortraitPort images;
    @Mock
    private ImageReferencePort references;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private ArbitrationPersistencePort arbitrations;
    @Mock
    private BriefingHandlerBlockPersistencePort handlerBlocks;

    private final Map<UUID, Briefing> briefingStore = new HashMap<>();
    private final Map<UUID, Report> reportStore = new HashMap<>();
    private final Map<UUID, Operative> operativeStore = new HashMap<>();
    private final Map<UUID, UserProfile> profileStore = new HashMap<>();
    private final Set<ArbitrationBlock> blocks = new HashSet<>();
    private final Map<UUID, List<BriefingHandlerBlock>> blockedHandlers = new HashMap<>();

    private BriefingService briefingService;
    private ReportService reportService;
    private Mission published;
    private Operative opA;
    private Operative opOther;
    private Operative opWithoutOwner;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ParticipationRestrictions restrictions = new ParticipationRestrictionService(profiles, arbitrations,
                handlerBlocks, new ParticipationRestrictionPolicy());
        ArbitrationFixtures.RecordingEvents events = new ArbitrationFixtures.RecordingEvents();
        briefingService = new BriefingService(briefings, missions, operatives, debriefs, CATALOG, new BriefingPolicy(),
                events, CLOCK, () -> Campaign.START, restrictions);
        reportService = new ReportService(reports, notes, operatives, CATALOG, new ReportPolicy(), events, CLOCK,
                new TitleImages(images, references), () -> Campaign.START, restrictions);
        when(briefings.findById(any())).thenAnswer(call -> Optional.ofNullable(briefingStore.get(call.getArgument(0))));
        when(briefings.save(any())).thenAnswer(call -> call.getArgument(0));
        when(reports.findById(any())).thenAnswer(call -> Optional.ofNullable(reportStore.get(call.getArgument(0))));
        when(reports.save(any())).thenAnswer(call -> call.getArgument(0));
        when(missions.findById(any())).thenAnswer(call -> Optional.of(published));
        when(operatives.findById(any()))
                .thenAnswer(call -> Optional.ofNullable(operativeStore.get(call.getArgument(0))));
        when(operatives.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(operativeStore::get).filter(Objects::nonNull).toList());
        when(operatives.search(any(), any(OperativeFilter.class), any())).thenAnswer(call -> {
            String faction = call.getArgument(0);
            List<Operative> found = operativeStore.values().stream()
                    .filter(operative -> faction.equals(operative.getFaction())).toList();
            return new Page<>(found, 0, 1000, found.size());
        });
        when(profiles.findById(any())).thenAnswer(call -> Optional.ofNullable(profileStore.get(call.getArgument(0))));
        when(profiles.findAllById(anyCollection())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0))
                .stream().map(profileStore::get).filter(Objects::nonNull).toList());
        when(arbitrations.findActiveBlocksOf(anyCollection())).thenAnswer(call -> Set.copyOf(blocks));
        when(handlerBlocks.findByBriefing(any())).thenAnswer(call -> blockedHandlers.getOrDefault(
                call.getArgument(0), List.of()));

        published = Mission.builder().id(UUID.randomUUID()).name("SYN Mission").published(true)
                .factions(List.of(ALPHA, BETA)).start(EARLIER).build();
        opA = known(operative(PLAYER_A_ID, ALPHA));
        opOther = known(operative(OTHER_ID, ALPHA));
        opWithoutOwner = known(operative(null, ALPHA));
        profile(COMMANDER_ID);
        profile(PLAYER_A_ID);
        profile(OTHER_ID);
        profile(PLAYER_B_ID);
    }

    // ---- briefings ----

    @Test
    void aHandlerWithoutRestrictionRegisters() {
        Briefing stored = storedBriefing();

        assertThat(briefingService.mayRegister(ALPHA, stored.getId(), opA.getId(), PLAYER_A)).isTrue();
        Briefing result = briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(result.participant(opA.getId())).isPresent();
    }

    @Test
    void anInactiveProfileOfTheHandlerBlocksTheRegistration() {
        Briefing stored = storedBriefing();
        profileStore.put(PLAYER_A_ID, profileStore.get(PLAYER_A_ID).toBuilder().locked(EARLIER).build());

        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A));
        assertThat(briefingService.mayRegister(ALPHA, stored.getId(), opA.getId(), PLAYER_A)).isFalse();
    }

    @Test
    void aMissingProfileOfTheHandlerBlocksTheRegistration() {
        Briefing stored = storedBriefing();
        profileStore.remove(PLAYER_A_ID);

        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A));
    }

    @Test
    void aBlacklistOfTheHandlerOrOfTheCommanderBlocksTheRegistration() {
        Briefing stored = storedBriefing();
        blacklist(PLAYER_A_ID, COMMANDER_ID);
        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A));

        blacklist(PLAYER_A_ID);
        blacklist(COMMANDER_ID, PLAYER_A_ID);
        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), COMMANDER));
    }

    @Test
    void aBlacklistBetweenTheHandlerAndAConfirmedHandlerBlocksTheRegistration() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opOther.getId(), true, true));
        blacklist(OTHER_ID, PLAYER_A_ID);

        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A));
    }

    @Test
    void aTentativeHandlerIsNoParticipant() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opOther.getId(), true, false));
        blacklist(OTHER_ID, PLAYER_A_ID);

        assertThat(briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A)
                .participant(opA.getId())).isPresent();
    }

    @Test
    void theArbitrationBlocklistBlocksTheRegistration() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opOther.getId(), true, true));
        blocks.add(ArbitrationBlock.of(PLAYER_A_ID, OTHER_ID, ARBITRATION));

        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A));
    }

    @Test
    void aHandlerBlockOfTheBriefingBlocksTheRegistrationAndTheAdd() {
        Briefing stored = storedBriefing();
        blockedHandlers.put(stored.getId(), List.of(new BriefingHandlerBlock(stored.getId(), PLAYER_A_ID,
                COMMANDER_ID, EARLIER)));

        assertBriefingBlocked(() -> briefingService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A));
        assertBriefingBlocked(() -> briefingService.add(ALPHA, stored.getId(), opA.getId(), false, COMMANDER));
        assertThat(briefingService.addableOperatives(stored.getId(), ALPHA, COMMANDER))
                .extracting(Operative::getId).doesNotContain(opA.getId()).contains(opOther.getId());
        assertThat(briefingService.addableOperativesOfOtherFactions(stored.getId(), ALPHA, ADMIN)).isEmpty();
    }

    @Test
    void anOperativeWithoutOwnerIsNeverBlocked() {
        Briefing stored = storedBriefing();
        profileStore.clear();

        assertThat(briefingService.add(ALPHA, stored.getId(), opWithoutOwner.getId(), false, ADMIN)
                .participant(opWithoutOwner.getId())).isPresent();
    }

    @Test
    void aRestrictionAddedAfterTheRegistrationBlocksTheConfirmation() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), true, false));
        blacklist(COMMANDER_ID, PLAYER_A_ID);

        assertBriefingBlocked(() -> briefingService.confirm(ALPHA, stored.getId(), opA.getId(), false, false,
                COMMANDER));
        assertThat(briefingStore.get(stored.getId()).participant(opA.getId()).orElseThrow().getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void reschedulingNeedsParticipantsThatMayShareTheSession() {
        Briefing stored = storedBriefing(OperativeParticipant.registered(opA.getId(), true, true),
                OperativeParticipant.registered(opOther.getId(), true, true));
        Briefing moved = stored.toBuilder().date(LATER.plusDays(1)).build();
        blacklist(PLAYER_A_ID, OTHER_ID);

        assertThatThrownBy(() -> briefingService.update(ALPHA, stored.getId(), moved, null, ORGA))
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::field, Violation::code)
                        .containsExactly(org.assertj.core.groups.Tuple.tuple("date",
                                Violation.PARTICIPATION_BLOCKED)));
        verify(briefings, never()).save(any());

        // A change that keeps the date, the zone, and the location does not check the session.
        Briefing renamed = stored.toBuilder().maxOperatives(6).build();
        assertThat(briefingService.update(ALPHA, stored.getId(), renamed, null, ORGA).getMaxOperatives())
                .isEqualTo(6);

        blacklist(PLAYER_A_ID);
        assertThat(briefingService.update(ALPHA, stored.getId(), moved, null, ORGA).getDate())
                .isEqualTo(moved.getDate());
    }

    // ---- reports ----

    @Test
    void theRestrictionsKeepAHandlerOutOfAReport() {
        Report stored = storedReport(OperativeReportDebrief.registered(opOther.getId(), true, true));
        assertThat(reportService.mayRegister(ALPHA, stored.getId(), opA.getId(), PLAYER_A)).isTrue();

        blocks.add(ArbitrationBlock.of(PLAYER_A_ID, OTHER_ID, ARBITRATION));

        assertThat(reportService.mayRegister(ALPHA, stored.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThatThrownBy(() -> reportService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A))
                .isInstanceOfSatisfying(InvalidReportException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.PARTICIPATION_BLOCKED));
        verify(reports, never()).save(any());
        verify(handlerBlocks, never()).findByBriefing(eq(stored.getId()));
    }

    @Test
    void aRestrictionAddedAfterTheRegistrationBlocksTheConfirmationOfAReport() {
        Report stored = storedReport(OperativeReportDebrief.registered(opA.getId(), true, false));
        profileStore.put(PLAYER_A_ID, profileStore.get(PLAYER_A_ID).toBuilder().deleted(EARLIER).build());

        assertThatThrownBy(() -> reportService.confirm(ALPHA, stored.getId(), opA.getId(), false, false, COMMANDER))
                .isInstanceOfSatisfying(InvalidReportException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.PARTICIPATION_BLOCKED));
        verify(reports, never()).save(any());
    }

    @Test
    void aHandlerWithoutRestrictionJoinsAReport() {
        Report stored = storedReport();

        Report result = reportService.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(result.member(opA.getId())).isPresent();
    }

    // ---- helpers ----

    private void assertBriefingBlocked(final org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                exception.violationCodes()).extracting(Violation::field, Violation::code)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("operative", Violation.PARTICIPATION_BLOCKED)));
        verify(briefings, never()).save(any());
    }

    private void profile(final UUID id) {
        profileStore.put(id, UserProfile.builder().id(id).name("SYN " + id).roles(Set.of(UserRole.HANDLER))
                .blacklist(Set.of()).created(EARLIER).modified(EARLIER).build());
    }

    private void blacklist(final UUID profile, final UUID... blocked) {
        profileStore.put(profile, profileStore.get(profile).toBuilder().blacklist(Set.of(blocked)).build());
    }

    private Operative known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
        return operative;
    }

    private Briefing storedBriefing(final OperativeParticipant... team) {
        Briefing briefing = Briefing.builder()
                .id(UUID.randomUUID())
                .version(2)
                .created(EARLIER)
                .modified(EARLIER)
                .mission(published.getId())
                .faction(ALPHA)
                .commander(COMMANDER_ID).commanderName("SYN Commander")
                .date(LATER)
                .timeZone("UTC")
                .location("SYN location")
                .maxOperatives(5)
                .reservedPlaces(0)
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
