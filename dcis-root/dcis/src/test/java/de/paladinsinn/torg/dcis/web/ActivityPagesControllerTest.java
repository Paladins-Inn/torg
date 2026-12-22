/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ActivityListView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
    private final ActivityPagesController controller = new ActivityPagesController(activities, callers, selection,
            views, mapper);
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
    }

    @Test
    void theBriefingsTabOfAnOperativeShowsTheFragment() {
        when(activities.activitiesOfOperative(ID, "f", true, new PageRequest(2, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(mapper.activities(frame, "/ctx/operative/" + ID + "/briefings", found, true, false)).thenReturn(list);

        String view = controller.ofOperative(ID, "f", true, 3, auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/activityResults");
        assertThat(model.getAttribute("view")).isSameAs(list);
    }

    @Test
    void theBriefingsOfACommanderShowTheFragmentWithTheirOwnId() {
        when(activities.briefingsOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.of("Bob Builder"));
        when(mapper.activities(frame, "/ctx/user-profile/" + BOB + "/briefings", "dcis-commander-briefings", found,
                false, true)).thenReturn(list);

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
}
