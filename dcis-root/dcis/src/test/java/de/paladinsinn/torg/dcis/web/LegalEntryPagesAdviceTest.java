/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.api.controller.ApiExceptionHandler;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The answers to an action that did not take place, because its legal history entry could not be written (ADR-053). */
class LegalEntryPagesAdviceTest {
    private static final LegalEntryNotWrittenException FAILURE = new LegalEntryNotWrittenException(
            HistoryOwnerType.OPERATIVE, UUID.fromString("00000000-0000-4000-8000-0000000000e1"),
            new IllegalStateException("synthetic failure"));

    @Test
    void thePagesTellTheUserThatNothingChanged() {
        OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
        FactionSelection selection = mock(FactionSelection.class);
        DcisViewMapper views = mock(DcisViewMapper.class);
        Authentication user = mock(Authentication.class);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/operative/1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        ConcurrentModel model = new ConcurrentModel();
        Frame frame = new Frame(null, "", "f", null, List.of(), List.of(), false, false, null, null, "/", List.of());
        ErrorView error = mock(ErrorView.class);
        when(callers.from(user)).thenReturn(OperativeCaller.anonymous());
        when(selection.current(request)).thenReturn("f");
        when(views.frame(request, OperativeCaller.anonymous(), "f")).thenReturn(frame);
        when(views.error(frame, "error.legal-entry.title", "error.legal-entry.text")).thenReturn(error);

        String view = new LegalEntryPagesAdvice(callers, selection, views).notWritten(FAILURE, user, request, response,
                model);

        assertThat(view).isEqualTo("dcis/pages/error");
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(model.getAttribute("view")).isSameAs(error);
    }

    @Test
    void theApiAnswersWithAProblem() {
        MessageLocalizer texts = mock(MessageLocalizer.class);
        when(texts.text(anyString(), any(Object[].class))).thenAnswer(call -> call.getArgument(0));

        var answer = new ApiExceptionHandler(texts).legalEntryNotWritten(FAILURE);

        assertThat(answer.getStatusCode().value()).isEqualTo(503);
        assertThat(answer.getBody()).isNotNull();
        assertThat(answer.getBody().getTitle()).isEqualTo("api.problem.legal-entry-not-written.title");
        assertThat(answer.getBody().getDetail()).isEqualTo("api.problem.legal-entry-not-written.detail");
    }
}
