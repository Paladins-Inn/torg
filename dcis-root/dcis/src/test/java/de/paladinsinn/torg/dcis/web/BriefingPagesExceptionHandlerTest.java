/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefExistsException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The error pages of the mission, briefing, debrief, activity, and history pages: 404, 403, and 409 with the error
 * view in the layout of the selected faction.
 */
class BriefingPagesExceptionHandlerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final BriefingPagesExceptionHandler handler = new BriefingPagesExceptionHandler(callers, selection, views);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/missions/" + ID);
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), false, false, null, null,
            "/missions", List.of());
    private final ErrorView error = mock(ErrorView.class);

    @BeforeEach
    void setUp() {
        OperativeCaller caller = OperativeCaller.anonymous();
        when(callers.from(auth)).thenReturn(caller);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(request, caller, "f")).thenReturn(frame);
    }

    private void expect(final String view, final int status, final String title, final String text) {
        when(views.error(frame, title, text)).thenReturn(error);
        assertThat(view).isEqualTo("dcis/pages/error");
        assertThat(response.getStatus()).isEqualTo(status);
    }

    @Test
    void missingObjectsLeadToTheHomePageWithANotification() {
        List<RuntimeException> exceptions = List.of(new UnknownFactionException("x"),
                new MissionNotFoundException("f", ID), new BriefingNotFoundException("f", ID),
                new DebriefNotFoundException("f", ID), new OperativeNotFoundException("f", ID));

        for (RuntimeException exception : exceptions) {
            MockHttpServletResponse each = new MockHttpServletResponse();
            ConcurrentModel eachModel = new ConcurrentModel();

            String view = handler.notFound(exception, auth, request, each, eachModel);

            // the page of a missing object leads to the home page, which names the reason (no 404 page any more)
            assertThat(view).isNull();
            assertThat(each.getStatus()).isEqualTo(303);
            assertThat(each.getHeader("Location")).isEqualTo("/?notice=not-found");
            assertThat(eachModel.getAttribute("view")).isNull();
        }
    }

    @Test
    void deniedAccessGets403() {
        when(views.error(frame, "error.forbidden.title", "error.forbidden.text")).thenReturn(error);

        String view = handler.forbidden(new OperativeAccessDeniedException("alice", ID), auth, request, response,
                model);

        expect(view, 403, "error.forbidden.title", "error.forbidden.text");
        assertThat(model.getAttribute("view")).isSameAs(error);
    }

    @Test
    void conflictsGet409() {
        when(views.error(frame, "error.conflict.title", "error.conflict.text")).thenReturn(error);

        String changed = handler.conflict(new ConcurrentChangeException(HistoryOwnerType.MISSION, ID, 1, 2), auth,
                request, response, model);

        expect(changed, 409, "error.conflict.title", "error.conflict.text");
        assertThat(model.getAttribute("view")).isSameAs(error);

        MockHttpServletResponse second = new MockHttpServletResponse();
        String exists = handler.conflict(new DebriefExistsException(ID), auth, request, second, new ConcurrentModel());

        assertThat(exists).isEqualTo("dcis/pages/error");
        assertThat(second.getStatus()).isEqualTo(409);
    }
}
