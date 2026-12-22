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
import de.paladinsinn.torg.dcis.web.model.CommanderView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.servlet.View;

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
 * The activity pages: the Briefings tab of an operative and the pages of a commander, as full page or, for HTMX, as
 * fragment, and the redirect to the page of the signed in user.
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
    private final MockHttpServletResponse response = new MockHttpServletResponse();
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
    void ownRedirectsToThePageOfTheUserProfileOfTheUser() {
        when(callers.from(auth)).thenReturn(new OperativeCaller("Zoë Müller", Set.of(), ALICE));

        String result = controller.own(auth, request);

        // The page of a commander is named by the id of the user profile, never by the user name (ADR-056).
        assertThat(result).isEqualTo("redirect:/commander/" + ALICE);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
    }

    @Test
    void ownIsDeniedWithoutUserProfile() {
        when(callers.from(auth)).thenReturn(new OperativeCaller("alice", Set.of("COMMANDER")));

        assertThatThrownBy(() -> controller.own(auth, request)).isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void theCommanderPageShowsTheFullPageWithTheNameOfTheProfile() {
        CommanderView page = mock(CommanderView.class);
        when(activities.activitiesOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(mapper.activities(frame, "/ctx/commander/" + BOB, found, false, true)).thenReturn(list);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.of("Bob Builder"));
        when(mapper.commander(frame, BOB, "Bob Builder", caller, list)).thenReturn(page);

        String view = controller.ofCommander(BOB, false, 1, null, auth, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/commander");
        assertThat(model.getAttribute("view")).isSameAs(page);
        assertThat(response.getHeader(HttpHeaders.VARY)).isEqualTo("HX-Request");
    }

    @Test
    void theCommanderPageOfAnUnknownProfileIsNotFound() {
        when(activities.activitiesOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(mapper.activities(frame, "/ctx/commander/" + BOB, found, false, true)).thenReturn(list);
        when(activities.commanderName(BOB, caller)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.ofCommander(BOB, false, 1, null, auth, request, response, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThat(model.getAttribute("view")).isNull();
    }

    @Test
    void theCommanderPageOfAnotherCommanderIsDeniedLikeTheUseCaseDecides() {
        when(activities.activitiesOfCommander("f", BOB, false, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), caller))
                .thenThrow(new OperativeAccessDeniedException("alice", null));

        assertThatThrownBy(() -> controller.ofCommander(BOB, false, 1, null, auth, request, response, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(model.getAttribute("view")).isNull();
    }

    @Test
    void theCommanderPageShowsOnlyTheTilesForHtmx() {
        when(activities.activitiesOfCommander("f", BOB, false, new PageRequest(1, BriefingViewMapper.PAGE_SIZE), caller))
                .thenReturn(found);
        when(mapper.activities(frame, "/ctx/commander/" + BOB, found, false, true)).thenReturn(list);

        String view = controller.ofCommander(BOB, false, 2, "true", auth, request, response, model);

        assertThat(view).isEqualTo("dcis/fragments/activityResults");
        assertThat(model.getAttribute("view")).isSameAs(list);
        assertThat(response.getHeader(HttpHeaders.VARY)).isEqualTo("HX-Request");
    }

    @Test
    void theCommanderPageListsTheOwnDeletedEntriesOnRequest() {
        when(activities.activitiesOfCommander("f", BOB, true, new PageRequest(0, BriefingViewMapper.PAGE_SIZE),
                caller)).thenReturn(found);
        when(mapper.activities(frame, "/ctx/commander/" + BOB, found, true, true)).thenReturn(list);

        String view = controller.ofCommander(BOB, true, 1, "true", auth, request, response, model);

        assertThat(view).isEqualTo("dcis/fragments/activityResults");
        assertThat(model.getAttribute("view")).isSameAs(list);
    }
}
