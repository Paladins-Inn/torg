/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeBriefing;
import de.paladinsinn.torg.dcis.application.port.in.OperativeReport;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.OTHER_COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.LATER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The merged, sorted, and paged list of briefings and reports of an operative or a commander.
 */
@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {
    private static final int CHUNK = ActivityService.CHUNK;
    private static final PageRequest FIRST_CHUNK = new PageRequest(0, CHUNK);

    @Mock
    private BriefingQuery briefings;
    @Mock
    private ReportQuery reports;
    @Mock
    private MissionPersistencePort missions;
    @Mock
    private UserProfilePersistencePort profiles;

    private ActivityService service;

    @BeforeEach
    void setUp() {
        service = new ActivityService(briefings, reports, missions, profiles);
    }

    @Test
    void requiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new ActivityService(null, reports, missions, profiles));
        assertThatNullPointerException().isThrownBy(() -> new ActivityService(briefings, null, missions, profiles));
        assertThatNullPointerException().isThrownBy(() -> new ActivityService(briefings, reports, null, profiles));
        assertThatNullPointerException().isThrownBy(() -> new ActivityService(briefings, reports, missions, null));
    }

    @Test
    void activitiesOfAnOperativeMergeBriefingsAndReportsLatestFirstUndatedLast() {
        UUID operative = UUID.randomUUID();
        OperativeBriefing confirmed = new OperativeBriefing(UUID.randomUUID(), UUID.randomUUID(), "SYN Mission",
                ALPHA, NOW, "SYN location", ParticipationStatus.CONFIRMED, false, OutcomeLevel.GOOD, null, null, null, null);
        OperativeBriefing tentative = new OperativeBriefing(UUID.randomUUID(), UUID.randomUUID(), null, BETA,
                EARLIER, "SYN elsewhere", ParticipationStatus.TENTATIVE, true, null, null, null, EARLIER, null);
        OperativeReport debriefed = new OperativeReport(UUID.randomUUID(), "SYN Report", ALPHA, LATER,
                OutcomeLevel.OUTSTANDING, ParticipationStatus.CONFIRMED, false, OutcomeLevel.FAILED, null, false, null, null);
        OperativeReport undated = new OperativeReport(UUID.randomUUID(), "SYN Undated", ALPHA, null, null,
                ParticipationStatus.TENTATIVE, false, null, null, false, null, null);
        when(briefings.briefingsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(tentative, confirmed), 0, CHUNK, 2));
        when(reports.reportsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(undated, debriefed), 0, CHUNK, 2));

        Page<Activity> result = service.activitiesOfOperative(operative, ALPHA, false, new PageRequest(0, 10),
                PLAYER_A);

        assertThat(result.totalElements()).isEqualTo(4);
        assertThat(result.content()).extracting(Activity::type, Activity::id, Activity::name, Activity::faction,
                        Activity::location, Activity::status, Activity::crossFaction, Activity::success,
                        Activity::deleted)
                .containsExactly(
                        tuple(ActivityType.REPORT, debriefed.report(), "SYN Report", ALPHA, null,
                                ParticipationStatus.CONFIRMED, false, "FAILED", null),
                        tuple(ActivityType.BRIEFING, confirmed.briefing(), "SYN Mission", ALPHA, "SYN location",
                                ParticipationStatus.CONFIRMED, false, "GOOD", null),
                        tuple(ActivityType.BRIEFING, tentative.briefing(), null, BETA, "SYN elsewhere",
                                ParticipationStatus.TENTATIVE, true, null, EARLIER),
                        tuple(ActivityType.REPORT, undated.report(), "SYN Undated", ALPHA, null,
                                ParticipationStatus.TENTATIVE, false, null, null));
        assertThat(result.content()).extracting(Activity::date).containsExactly(LATER, NOW, EARLIER, null);
    }

    @Test
    void activitiesOfTheSameDateAreOrderedById() {
        UUID operative = UUID.randomUUID();
        UUID low = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID high = UUID.fromString("00000000-0000-4000-8000-000000000002");
        when(briefings.briefingsOfOperative(operative, null, true, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(briefing(high, NOW)), 0, CHUNK, 1));
        when(reports.reportsOfOperative(operative, null, true, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(new OperativeReport(low, "SYN Report", ALPHA, NOW, OutcomeLevel.GOOD,
                        null, false, null, null, false, null, null)), 0, CHUNK, 1));

        assertThat(service.activitiesOfOperative(operative, null, true, new PageRequest(0, 10), PLAYER_A).content())
                .extracting(Activity::id).containsExactly(low, high);
    }

    @Test
    void allPagesOfLongListsAreReadAndTheResultIsPaged() {
        UUID operative = UUID.randomUUID();
        List<OperativeBriefing> all = new ArrayList<>();
        IntStream.range(0, CHUNK + 50).forEach(day -> all.add(briefing(UUID.randomUUID(), EARLIER.minusDays(day))));
        when(briefings.briefingsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(all.subList(0, CHUNK), 0, CHUNK, all.size()));
        when(briefings.briefingsOfOperative(operative, ALPHA, false, new PageRequest(1, CHUNK), PLAYER_A))
                .thenReturn(new Page<>(all.subList(CHUNK, all.size()), 1, CHUNK, all.size()));
        when(reports.reportsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(), 0, CHUNK, 0));

        Page<Activity> first = service.activitiesOfOperative(operative, ALPHA, false, new PageRequest(0, 20),
                PLAYER_A);
        Page<Activity> last = service.activitiesOfOperative(operative, ALPHA, false, new PageRequest(7, 20),
                PLAYER_A);
        Page<Activity> beyond = service.activitiesOfOperative(operative, ALPHA, false, new PageRequest(9, 20),
                PLAYER_A);

        assertThat(first.totalElements()).isEqualTo(150);
        assertThat(first.totalPages()).isEqualTo(8);
        assertThat(first.content()).hasSize(20);
        assertThat(first.content().getFirst().id()).isEqualTo(all.getFirst().briefing());
        assertThat(last.content()).hasSize(10);
        assertThat(last.content().getLast().id()).isEqualTo(all.getLast().briefing());
        assertThat(last.page()).isEqualTo(7);
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(150);
    }

    @Test
    void readAllStopsAfterTheOnlyPageOfAnEmptyList() {
        List<Integer> requested = new ArrayList<>();

        List<String> result = ActivityService.readAll(page -> {
            requested.add(page);
            return new Page<>(List.of(), page, CHUNK, 0);
        });

        assertThat(result).isEmpty();
        assertThat(requested).containsExactly(0);
    }

    @Test
    void activitiesOfACommanderNameTheMissionsOfTheBriefings() {
        Mission mission = Mission.builder().id(UUID.randomUUID()).name("SYN Mission").build();
        Briefing named = Briefing.builder().id(UUID.randomUUID()).mission(mission.getId()).faction(ALPHA)
                .commander(COMMANDER_ID).date(NOW).location("SYN location").build();
        Briefing orphan = Briefing.builder().id(UUID.randomUUID()).mission(UUID.randomUUID()).faction(ALPHA)
                .commander(COMMANDER_ID).date(EARLIER).location("SYN elsewhere").deleted(NOW).build();
        Report report = Report.builder().id(UUID.randomUUID()).name("SYN Report").commander(COMMANDER_ID)
                .faction(ALPHA).date(LATER).success(OutcomeLevel.GOOD).build();
        when(briefings.search(ALPHA, BriefingFilter.ofCommander(COMMANDER_ID), FIRST_CHUNK, COMMANDER))
                .thenReturn(new Page<>(List.of(orphan, named), 0, CHUNK, 2));
        when(missions.findByIds(any())).thenReturn(List.of(mission));
        Report withoutSuccess = Report.builder().id(UUID.randomUUID()).name("SYN Draft").commander(COMMANDER_ID)
                .faction(ALPHA).build();
        when(reports.search(ALPHA, ReportFilter.ofCommander(COMMANDER_ID), FIRST_CHUNK, COMMANDER))
                .thenReturn(new Page<>(List.of(report, withoutSuccess), 0, CHUNK, 2));

        Page<Activity> result = service.activitiesOfCommander(ALPHA, COMMANDER_ID, new PageRequest(0, 10),
                COMMANDER);

        assertThat(result.content()).extracting(Activity::type, Activity::id, Activity::name, Activity::location,
                        Activity::status, Activity::crossFaction, Activity::success, Activity::deleted)
                .containsExactly(
                        tuple(ActivityType.REPORT, report.getId(), "SYN Report", null, null, false, "GOOD", null),
                        tuple(ActivityType.BRIEFING, named.getId(), "SYN Mission", "SYN location", null, false, null,
                                null),
                        tuple(ActivityType.BRIEFING, orphan.getId(), null, "SYN elsewhere", null, false, null, NOW),
                        tuple(ActivityType.REPORT, withoutSuccess.getId(), "SYN Draft", null, null, false, null,
                                null));
        verify(missions).findByIds(List.of(orphan.getMission(), named.getMission()));
    }

    @Test
    void theCommanderListsOwnDeletedActivitiesOnRequest() {
        Briefing deleted = Briefing.builder().id(UUID.randomUUID()).mission(UUID.randomUUID()).faction(ALPHA)
                .commander(COMMANDER_ID).date(NOW).deleted(NOW).build();
        Report deletedReport = Report.builder().id(UUID.randomUUID()).name("SYN Report").commander(COMMANDER_ID)
                .faction(ALPHA).date(EARLIER).success(OutcomeLevel.GOOD).deleted(NOW).build();
        when(briefings.search(eq(ALPHA), any(), eq(FIRST_CHUNK), eq(COMMANDER)))
                .thenReturn(new Page<>(List.of(deleted), 0, CHUNK, 1));
        when(reports.search(eq(ALPHA), any(), eq(FIRST_CHUNK), eq(COMMANDER)))
                .thenReturn(new Page<>(List.of(deletedReport), 0, CHUNK, 1));
        when(missions.findByIds(any())).thenReturn(List.of());

        Page<Activity> result = service.activitiesOfCommander(ALPHA, COMMANDER_ID, true, new PageRequest(0, 10),
                COMMANDER);

        assertThat(result.content()).extracting(Activity::id, Activity::deleted)
                .containsExactly(tuple(deleted.getId(), NOW), tuple(deletedReport.getId(), NOW));
        ArgumentCaptor<BriefingFilter> briefingFilter = ArgumentCaptor.forClass(BriefingFilter.class);
        ArgumentCaptor<ReportFilter> reportFilter = ArgumentCaptor.forClass(ReportFilter.class);
        verify(briefings).search(eq(ALPHA), briefingFilter.capture(), eq(FIRST_CHUNK), eq(COMMANDER));
        verify(reports).search(eq(ALPHA), reportFilter.capture(), eq(FIRST_CHUNK), eq(COMMANDER));
        assertThat(briefingFilter.getValue()).isEqualTo(new BriefingFilter(null, COMMANDER_ID, null, null, true));
        assertThat(reportFilter.getValue()).isEqualTo(new ReportFilter(COMMANDER_ID, null, null, true));
    }

    @Test
    void anonymousCallersListNoActivitiesOfACommander() {
        PageRequest request = new PageRequest(0, 10);

        assertThatThrownBy(() -> service.activitiesOfCommander(ALPHA, COMMANDER_ID, request, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(briefings, reports, missions, profiles);
    }

    @Test
    void theCommanderNameIsReadByTheCommanderAndByManagers() {
        UserProfile profile = UserProfile.builder().id(COMMANDER_ID).name("SYN Commander").build();
        when(profiles.findById(COMMANDER_ID)).thenReturn(Optional.of(profile));

        assertThat(service.commanderName(COMMANDER_ID, COMMANDER)).contains("SYN Commander");
        assertThat(service.commanderName(COMMANDER_ID, JUDGE)).contains("SYN Commander");
    }

    @Test
    void theCommanderNameIsEmptyForAnUnknownProfile() {
        when(profiles.findById(COMMANDER_ID)).thenReturn(Optional.empty());

        assertThat(service.commanderName(COMMANDER_ID, COMMANDER)).isEmpty();
    }

    @Test
    void anonymousCallersAndOtherCommandersDoNotReadTheCommanderName() {
        assertThatThrownBy(() -> service.commanderName(COMMANDER_ID, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.commanderName(COMMANDER_ID, OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(profiles);
    }

    @Test
    void aCallerWithoutProfileDoesNotReadTheCommanderName() {
        assertThatThrownBy(() -> service.commanderName(COMMANDER_ID, ServiceFixtures.WITHOUT_PROFILE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(profiles);
    }

    private static OperativeBriefing briefing(final UUID id, final OffsetDateTime date) {
        return new OperativeBriefing(id, UUID.randomUUID(), "SYN Mission", ALPHA, date, "SYN location",
                ParticipationStatus.CONFIRMED, false, null, null, null, null, null);
    }

    @Test
    void theBriefingsOfACommanderAreListedAloneWithTheirMissionName() {
        Mission mission = Mission.builder().id(UUID.randomUUID()).name("SYN Mission").build();
        Briefing named = Briefing.builder().id(UUID.randomUUID()).mission(mission.getId()).faction(ALPHA)
                .commander(COMMANDER_ID).date(NOW).location("SYN location").build();
        Briefing orphan = Briefing.builder().id(UUID.randomUUID()).mission(UUID.randomUUID()).faction(ALPHA)
                .commander(COMMANDER_ID).date(EARLIER).deleted(NOW).build();
        when(briefings.search(eq(ALPHA), any(), eq(FIRST_CHUNK), eq(COMMANDER)))
                .thenReturn(new Page<>(List.of(orphan, named), 0, CHUNK, 2));
        when(missions.findByIds(any())).thenReturn(List.of(mission));

        Page<Activity> result = service.briefingsOfCommander(ALPHA, COMMANDER_ID, true, new PageRequest(0, 10),
                COMMANDER);

        assertThat(result.content()).extracting(Activity::type, Activity::id, Activity::name, Activity::deleted)
                .containsExactly(tuple(ActivityType.BRIEFING, named.getId(), "SYN Mission", null),
                        tuple(ActivityType.BRIEFING, orphan.getId(), null, NOW));
        verifyNoInteractions(reports);
    }

    @Test
    void theReportsOfACommanderAreListedAlone() {
        Report report = Report.builder().id(UUID.randomUUID()).name("SYN Report").commander(COMMANDER_ID)
                .faction(ALPHA).date(LATER).success(OutcomeLevel.GOOD).build();
        Report draft = Report.builder().id(UUID.randomUUID()).name("SYN Draft").commander(COMMANDER_ID)
                .faction(ALPHA).build();
        when(reports.search(eq(ALPHA), any(), eq(FIRST_CHUNK), eq(COMMANDER)))
                .thenReturn(new Page<>(List.of(draft, report), 0, CHUNK, 2));

        Page<Activity> result = service.reportsOfCommander(ALPHA, COMMANDER_ID, false, new PageRequest(0, 10),
                COMMANDER);

        assertThat(result.content()).extracting(Activity::type, Activity::id, Activity::success)
                .containsExactly(tuple(ActivityType.REPORT, report.getId(), "GOOD"),
                        tuple(ActivityType.REPORT, draft.getId(), null));
        verifyNoInteractions(briefings);
    }

    @Test
    void anonymousCallersListNoBriefingsAndNoReportsOfACommander() {
        PageRequest request = new PageRequest(0, 10);

        assertThatThrownBy(() -> service.briefingsOfCommander(ALPHA, COMMANDER_ID, false, request, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.reportsOfCommander(ALPHA, COMMANDER_ID, false, request, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(briefings, reports);
    }

    @Test
    void theBriefingsOfAnOperativeInARangeAreTheActiveOnesOfTheRangeEarliestFirst() {
        UUID operative = UUID.randomUUID();
        UUID low = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID high = UUID.fromString("00000000-0000-4000-8000-000000000002");
        OperativeBriefing undated = briefing(UUID.randomUUID(), null);
        List<OperativeBriefing> all = List.of(briefing(UUID.randomUUID(), LATER), briefing(high, NOW),
                briefing(UUID.randomUUID(), EARLIER.minusDays(1)), briefing(low, NOW), briefing(UUID.randomUUID(),
                        EARLIER), undated);
        when(briefings.briefingsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(all, 0, CHUNK, all.size()));

        List<Activity> result = service.briefingsOfOperative(operative, ALPHA, EARLIER, LATER, PLAYER_A);

        // the start is part of the range, the end is not
        assertThat(result).hasSize(3);
        assertThat(result).extracting(Activity::type).containsOnly(ActivityType.BRIEFING);
        assertThat(result).extracting(Activity::date).containsExactly(EARLIER, NOW, NOW);
        assertThat(result.subList(1, 3)).extracting(Activity::id).containsExactly(low, high);
        verifyNoInteractions(reports);
    }

    @Test
    void theBriefingsOfAnOperativeInARangeKeepTheSuccessOfTheDebrief() {
        UUID operative = UUID.randomUUID();
        OperativeBriefing debriefed = new OperativeBriefing(UUID.randomUUID(), UUID.randomUUID(), "SYN Mission",
                ALPHA, NOW, "SYN location", ParticipationStatus.CONFIRMED, false, OutcomeLevel.GOOD, null, null, null, null);
        when(briefings.briefingsOfOperative(operative, null, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(debriefed), 0, CHUNK, 1));

        assertThat(service.briefingsOfOperative(operative, null, EARLIER, LATER, PLAYER_A))
                .extracting(Activity::success).containsExactly("GOOD");
    }

    @Test
    void activitiesOfAnOperativeCarryTheTextOfTheRatingAndTheArbitrationSubject() {
        UUID operative = UUID.randomUUID();
        UUID debrief = UUID.randomUUID();
        OperativeBriefing debriefed = new OperativeBriefing(UUID.randomUUID(), UUID.randomUUID(), "SYN Mission",
                ALPHA, NOW, null, ParticipationStatus.CONFIRMED, false, OutcomeLevel.FAILED, "SYN rating", debrief,
                null, null);
        OperativeBriefing open = new OperativeBriefing(UUID.randomUUID(), UUID.randomUUID(), "SYN Open", ALPHA,
                EARLIER, null, ParticipationStatus.CONFIRMED, false, null, null, null, null, null);
        OperativeReport report = new OperativeReport(UUID.randomUUID(), "SYN Report", ALPHA, LATER, OutcomeLevel.GOOD,
                ParticipationStatus.CONFIRMED, false, OutcomeLevel.GOOD, "SYN report rating", true, null, null);
        when(briefings.briefingsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(debriefed, open), 0, CHUNK, 2));
        when(reports.reportsOfOperative(operative, ALPHA, false, FIRST_CHUNK, PLAYER_A))
                .thenReturn(new Page<>(List.of(report), 0, CHUNK, 1));

        assertThat(service.activitiesOfOperative(operative, ALPHA, false, new PageRequest(0, 10), PLAYER_A).content())
                .extracting(Activity::successText, Activity::subject)
                .containsExactly(
                        tuple("SYN report rating", ArbitrationSubject.report(report.report())),
                        tuple("SYN rating", ArbitrationSubject.debrief(debrief)),
                        tuple(null, null));
        assertThat(service.briefingsOfOperative(operative, ALPHA, EARLIER, LATER, PLAYER_A))
                .extracting(Activity::successText, Activity::subject)
                .containsExactly(tuple(null, null), tuple("SYN rating", ArbitrationSubject.debrief(debrief)));
    }

    @Test
    void theBriefingsOfACommanderInARangeAreSearchedInTheRangeEarliestFirst() {
        Briefing later = Briefing.builder().id(UUID.randomUUID()).mission(UUID.randomUUID()).faction(ALPHA)
                .commander(COMMANDER_ID).date(NOW).build();
        Briefing earlier = Briefing.builder().id(UUID.randomUUID()).mission(UUID.randomUUID()).faction(ALPHA)
                .commander(COMMANDER_ID).date(EARLIER).build();
        BriefingFilter range = new BriefingFilter(null, COMMANDER_ID, EARLIER, LATER, false);
        when(briefings.search(ALPHA, range, FIRST_CHUNK, COMMANDER))
                .thenReturn(new Page<>(List.of(later, earlier), 0, CHUNK, 2));
        when(missions.findByIds(any())).thenReturn(List.of());

        List<Activity> result = service.briefingsOfCommander(ALPHA, COMMANDER_ID, EARLIER, LATER, COMMANDER);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(Activity::id).containsExactly(earlier.getId(), later.getId());
        verifyNoInteractions(reports);
    }

    @Test
    void anonymousCallersListNoBriefingsOfACommanderInARange() {
        assertThatThrownBy(() -> service.briefingsOfCommander(ALPHA, COMMANDER_ID, EARLIER, LATER, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(briefings, reports, missions);
    }
}
