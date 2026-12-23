/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;

import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The error pages of the report and note pages: no existence leak, and the way back to the right list. */
class ReportsPagesExceptionHandlerTest {
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private final ReportsPagesExceptionHandler handler = new ReportsPagesExceptionHandler(callers, selection, views);

    @BeforeEach
    void setUp() {
        request.setContextPath("/ctx");
        when(callers.from(null)).thenReturn(de.paladinsinn.torg.dcis.application.port.in.OperativeCaller.anonymous());
        when(selection.current(request)).thenReturn(HOME);
        when(views.frame(any(), any(), any())).thenReturn(ReportsWebFixtures.frame(t, false));
    }

    private ErrorView error() {
        return (ErrorView) model.get("view");
    }

    @Test
    void aMissingOrInvisibleReportLeadsToTheHomePageWithANotification() {
        request.setRequestURI("/ctx/reports/x");

        String view = handler.notFound(new ReportNotFoundException(null, ReportsWebFixtures.REPORT_ID), null,
                request, response, model);

        assertThat(view).isNull();
        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/ctx/?notice=not-found");
        assertThat(model.get("view")).isNull();
    }

    @Test
    void anUnknownFactionOnTheNotePagesLeadsToTheHomePageWithANotification() {
        request.setRequestURI("/ctx/notes-to-operatives");

        handler.notFound(new UnknownFactionException("x"), null, request, response, model);

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/ctx/?notice=not-found");
    }

    @Test
    void anErrorPageOfTheNotePagesLeadsBackToTheNotes() {
        request.setRequestURI("/ctx/notes-to-operatives");

        handler.forbidden(new OperativeAccessDeniedException("alice", null), null, request, response, model);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(error().backUrl()).isEqualTo("/ctx/notes-to-operatives");
    }

    @Test
    void aRejectedFilterIsABadRequestBackToTheReports() {
        request.setRequestURI("/ctx/reports");

        String view = handler.invalidFilter(new InvalidFilterException("commander"), null, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/error");
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(error().backUrl()).isEqualTo("/ctx/reports");
        assertThat(error().text()).isEqualTo("error.invalid-filter.text");
        assertThat(new InvalidFilterException("commander").parameter()).isEqualTo("commander");
    }

    @Test
    void deniedAccessIsForbidden() {
        request.setRequestURI("/ctx/reports/new");

        handler.forbidden(new OperativeAccessDeniedException("u", null), null, request, response, model);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(error().title()).isEqualTo("error.forbidden.title");
    }

    @Test
    void aFormFromAnotherSiteIsForbiddenAndAFormOfAnotherFactionIsABadRequest() {
        request.setRequestURI("/ctx/reports/new");

        handler.rejected(new RejectedFormException(RejectedFormException.Reason.CROSS_SITE), null, request,
                response, model);
        assertThat(response.getStatus()).isEqualTo(403);

        handler.rejected(new RejectedFormException(RejectedFormException.Reason.FACTION_CHANGED), null, request,
                response, model);
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(error().title()).isEqualTo("error.faction-changed.title");
    }
}
