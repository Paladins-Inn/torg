/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ActivityListView;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The activity fragments: the Briefings tab of an operative and the briefings and reports of a commander in the
 * Commander tab of the user profile.
 */
class ActivityPagesControllerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ALICE = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID BOB = UUID.fromString("90000000-0000-4000-8000-000000000003");

    private final ActivityQuery activities = mock(ActivityQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final BriefingViewMapper mapper = mock(BriefingViewMapper.class);
    private final FormDates dates = mock(FormDates.class);
    private final ArbitrationQuery arbitrations = mock(ArbitrationQuery.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
    private final ActivityPagesController controller = new ActivityPagesController(activities, callers, selection,
            views, mapper, new CalendarMonths(dates, clock), arbitrations);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), true, false, "alice", null,
            "/commander", List.of());
    private final OperativeCaller caller = new OperativeCaller("alice", Set.of("PLAYER"), ALICE);
    private final Page<Activity> found = new Page<>(List.of(), 0, BriefingViewMapper.PAGE_SIZE, 0);
    private final ActivityListView list = mock(ActivityListView.class);

    @BeforeEach
    void setUp() {
        when(callers.from(auth)).thenReturn(caller);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(dates.zone()).thenReturn(ZoneId.of("UTC"));
    }

    @Test
    void theBriefingsTabOfAnOperativeShowsTheFragment() {
        when(activities.activitiesOfOperative(ID, "f", true, new PageRequest(2, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(mapper.activities(frame, "/ctx/operative/" + ID + "/briefings", found, true, false, Set.of()))
                .thenReturn(list);

        String view = controller.ofOperative(ID, "f", true, 3, auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/activityResults");
        assertThat(model.getAttribute("view")).isSameAs(list);
    }

    @Test
    void thePersonnelFileOffersTheArbitrationOnlyForTheSubjectsThatTheUseCaseAllows() {
        ArbitrationSubject allowed = ArbitrationSubject.debrief(UUID.randomUUID());
        ArbitrationSubject denied = ArbitrationSubject.report(UUID.randomUUID());
        Page<Activity> rated = new Page<>(List.of(activity(allowed), activity(denied), activity(null)), 0,
                BriefingViewMapper.PAGE_SIZE, 3);
        when(activities.activitiesOfOperative(eq(ID), any(), eq(false), any(), any())).thenReturn(rated);
        when(arbitrations.mayStart(allowed, caller)).thenReturn(true);
        when(mapper.activities(frame, "/ctx/operative/" + ID + "/briefings", rated, false, false, Set.of(allowed)))
                .thenReturn(list);

        controller.ofOperative(ID, null, false, 1, auth, request, model);

        assertThat(model.getAttribute("view")).isSameAs(list);
        verify(arbitrations).mayStart(denied, caller);
        verify(arbitrations, times(2)).mayStart(any(), any());
    }

    @Test
    void anAnonymousReaderOfThePersonnelFileIsNeverAskedAboutArbitrations() {
        OperativeCaller anonymous = OperativeCaller.anonymous();
        when(callers.from(auth)).thenReturn(anonymous);
        Page<Activity> rated = new Page<>(List.of(activity(ArbitrationSubject.report(UUID.randomUUID()))), 0,
                BriefingViewMapper.PAGE_SIZE, 1);
        when(activities.activitiesOfOperative(eq(ID), any(), eq(false), any(), any())).thenReturn(rated);

        controller.ofOperative(ID, null, false, 1, auth, request, model);

        verify(mapper).activities(frame, "/ctx/operative/" + ID + "/briefings", rated, false, false, Set.of());
        verifyNoInteractions(arbitrations);
    }

    private static Activity activity(final ArbitrationSubject subject) {
        return new Activity(ActivityType.BRIEFING, UUID.randomUUID(), "SYN Mission", "f", null, null, null, false,
                null, null, subject, null, null);
    }

    @Test
    void theBriefingsOfACommanderShowTheFragmentWithTheirOwnId() {
        when(activities.briefingsOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.of("Bob Builder"));
        when(mapper.activities(frame, "/ctx/user-profile/" + BOB + "/briefings", "dcis-commander-briefings", found,
                false, true, true)).thenReturn(list);

        String view = controller.ofCommanderBriefings(BOB, false, 1, auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/activityResults");
        assertThat(model.getAttribute("view")).isSameAs(list);
    }

    @Test
    void theReportsOfACommanderShowTheFragmentWithTheirOwnId() {
        when(activities.reportsOfCommander("f", BOB, true, new PageRequest(1, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.of("Bob Builder"));
        when(mapper.activities(frame, "/ctx/user-profile/" + BOB + "/reports", "dcis-commander-reports", found,
                true, true)).thenReturn(list);

        String view = controller.ofCommanderReports(BOB, true, 2, auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/activityResults");
        assertThat(model.getAttribute("view")).isSameAs(list);
    }

    @Test
    void theBriefingsAndReportsOfAnUnknownProfileAreNotFound() {
        when(activities.briefingsOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(activities.reportsOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.ofCommanderBriefings(BOB, false, 1, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.ofCommanderReports(BOB, false, 1, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThat(model.getAttribute("view")).isNull();
    }

    @Test
    void theBriefingsAndReportsOfAnotherCommanderAreHiddenLikeAnUnknownProfile() {
        when(activities.briefingsOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenThrow(new OperativeAccessDeniedException("alice", null));
        when(activities.reportsOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenThrow(new OperativeAccessDeniedException("alice", null));

        // The use case denies the read; the pages answer 404, so they do not reveal the commander.
        assertThatThrownBy(() -> controller.ofCommanderBriefings(BOB, false, 1, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.ofCommanderReports(BOB, false, 1, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThat(model.getAttribute("view")).isNull();
    }

    @Test
    void theBriefingsTabOfAnOperativeShowsTheCalendarOfTheMonth() {
        List<Activity> month = List.of();
        when(activities.briefingsOfOperative(ID, "f", OffsetDateTime.parse("2026-03-01T00:00:00Z"),
                OffsetDateTime.parse("2026-04-01T00:00:00Z"), caller)).thenReturn(month);
        CalendarView calendar = mock(CalendarView.class);
        CalendarSectionView section = mock(CalendarSectionView.class);
        String url = "/ctx/operative/" + ID + "/briefings";
        when(mapper.activityCalendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 12, 21), month,
                url + "?view=calendar")).thenReturn(calendar);
        when(mapper.calendarSection("dcis-activities", url, calendar)).thenReturn(section);

        String view = controller.ofOperativeCalendar(ID, "f", "2026-03", auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/calendarResults");
        assertThat(model.getAttribute("view")).isSameAs(section);
    }

    @Test
    void theMissionsTabOfACommanderShowsTheCalendarOfTheCurrentMonthForAMissingMonth() {
        List<Activity> month = List.of();
        when(activities.briefingsOfCommander("f", BOB, OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                OffsetDateTime.parse("2027-01-01T00:00:00Z"), caller)).thenReturn(month);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.of("Bob Builder"));
        CalendarView calendar = mock(CalendarView.class);
        CalendarSectionView section = mock(CalendarSectionView.class);
        String url = "/ctx/user-profile/" + BOB + "/briefings";
        when(mapper.activityCalendar(frame, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 21), month,
                url + "?view=calendar")).thenReturn(calendar);
        when(mapper.calendarSection("dcis-commander-briefings", url, calendar)).thenReturn(section);

        String view = controller.ofCommanderCalendar(BOB, null, auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/calendarResults");
        assertThat(model.getAttribute("view")).isSameAs(section);
    }

    @Test
    void theCalendarOfAnUnknownOrHiddenCommanderIsNotFound() {
        when(activities.briefingsOfCommander(eq("f"), eq(BOB), any(), any(), eq(caller))).thenReturn(List.of());
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.ofCommanderCalendar(BOB, "2026-03", auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);

        when(activities.briefingsOfCommander(eq("f"), eq(BOB), any(), any(), eq(caller)))
                .thenThrow(new OperativeAccessDeniedException("alice", null));
        assertThatThrownBy(() -> controller.ofCommanderCalendar(BOB, "2026-03", auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThat(model.getAttribute("view")).isNull();
    }
}
