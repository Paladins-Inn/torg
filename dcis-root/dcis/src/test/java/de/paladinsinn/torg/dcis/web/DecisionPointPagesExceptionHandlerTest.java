/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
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
 * The error answers of the pages of the decision points (ADR-062): a missing, deleted, or hidden decision point leads
 * to the home page with the notification {@code not-found}; denied access gets 403 and a concurrent change 409.
 */
class DecisionPointPagesExceptionHandlerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000d0ff");

    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final DecisionPointPagesExceptionHandler handler = new DecisionPointPagesExceptionHandler(callers,
            selection, views);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/history/" + ID);
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "", "f", null, List.of(), List.of(), false, false, null, null,
            "/history", List.of());
    private final ErrorView error = mock(ErrorView.class);

    @BeforeEach
    void setUp() {
        OperativeCaller caller = OperativeCaller.anonymous();
        when(callers.from(auth)).thenReturn(caller);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(request, caller, "f")).thenReturn(frame);
    }

    @Test
    void aHiddenDecisionPointLeadsToTheHomePageLikeAMissingOne() {
        for (RuntimeException exception : List.of(new DecisionPointNotFoundException(ID),
                new UnknownFactionException("x"))) {
            MockHttpServletResponse each = new MockHttpServletResponse();

            assertThat(handler.notFound(exception, auth, request, each, model)).isNull();
            assertThat(each.getStatus()).isEqualTo(303);
            assertThat(each.getHeader("Location")).isEqualTo("/?notice=not-found");
        }
    }

    @Test
    void deniedAccessGets403AndAConcurrentChange409() {
        when(views.error(frame, "error.forbidden.title", "error.forbidden.text")).thenReturn(error);
        assertThat(handler.forbidden(new OperativeAccessDeniedException("x", ID), auth, request, response, model))
                .isEqualTo("dcis/pages/error");
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(model.getAttribute("view")).isSameAs(error);

        MockHttpServletResponse conflict = new MockHttpServletResponse();
        ErrorView changed = mock(ErrorView.class);
        when(views.error(frame, "error.conflict.title", "error.conflict.text")).thenReturn(changed);
        ConcurrentChangeException exception = new ConcurrentChangeException(HistoryOwnerType.DECISION_POINT, ID, 1, 2);
        assertThat(handler.conflict(exception, auth, request, conflict, model)).isEqualTo("dcis/pages/error");
        assertThat(conflict.getStatus()).isEqualTo(409);
    }
}
