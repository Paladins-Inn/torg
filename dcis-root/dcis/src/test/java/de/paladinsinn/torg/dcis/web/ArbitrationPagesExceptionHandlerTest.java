/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The error answers of the arbitration pages (ADR-060): an unknown or hidden arbitration or subject leads back with
 * the notification {@code not-found}; a denied change answers with the 403 page that leads back to the list.
 */
class ArbitrationPagesExceptionHandlerTest {
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final ArbitrationPagesExceptionHandler handler = new ArbitrationPagesExceptionHandler(callers, selection,
            views);

    @Test
    void aDeniedChangeAnswersWithTheForbiddenPage() {
        var request = new MockHttpServletRequest("POST", "/arbitrations/x/delete");
        var response = new MockHttpServletResponse();
        var model = new ExtendedModelMap();
        var frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), true, false, "syn", null, "/ctx", List.of());
        when(callers.from(null)).thenReturn(OperativeCaller.anonymous());
        when(selection.current(request)).thenReturn("f");
        when(views.frame(request, OperativeCaller.anonymous(), "f")).thenReturn(frame);

        String view = handler.forbidden(new OperativeAccessDeniedException("syn", UUID.randomUUID()), null, request,
                response, model);

        assertThat(view).isEqualTo("dcis/pages/error");
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(model.get("view")).isEqualTo(new ErrorView(frame, "error.forbidden.title",
                "arbitration.error.forbidden", "/ctx/arbitrations"));
    }

    @Test
    void anUnknownArbitrationOrSubjectLeadsBackWithTheNotificationNotFound() {
        var response = new MockHttpServletResponse();
        var subject = new MockHttpServletResponse();

        assertThat(handler.notFound(new ArbitrationNotFoundException(UUID.randomUUID()),
                new MockHttpServletRequest("GET", "/arbitrations/x"), response)).isNull();
        assertThat(handler.notFound(new ArbitrationSubjectNotFoundException(ArbitrationSubjectType.DEBRIEF, null),
                new MockHttpServletRequest("GET", "/arbitrations/new"), subject)).isNull();

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo(Notice.NOT_FOUND.path());
        assertThat(subject.getHeader("Location")).isEqualTo(Notice.NOT_FOUND.path());
    }
}
