/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.servlet.HandlerMapping;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The button "Request arbitration" on the detail pages of debriefs and reports (ADR-060): only the GET request of a
 * detail page asks the use case, and only a user who may start the arbitration gets the start form.
 */
class ArbitrationStartAdviceTest {
    private static final UUID ID = UUID.fromString("a4d00000-0000-4000-8000-000000000021");

    private final ArbitrationQuery query = mock(ArbitrationQuery.class);
    private final ArbitrationStartAdvice advice = new ArbitrationStartAdvice(query, new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf));
    private final TestingAuthenticationToken handler = new TestingAuthenticationToken("syn-handler", "n/a",
            "ROLE_HANDLER");

    private static MockHttpServletRequest request(final String method, final String pattern) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/x");
        request.setContextPath("/ctx");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, pattern);
        return request;
    }

    @Test
    void anInvolvedUserGetsTheStartFormOfTheDebriefAndTheReport() {
        when(query.mayStart(any(), any())).thenReturn(true);

        assertThat(advice.arbitrationStartUrl(ID, handler, request("GET", ArbitrationStartAdvice.DEBRIEF_DETAIL)))
                .isEqualTo("/ctx/arbitrations/new?type=DEBRIEF&id=" + ID);
        assertThat(advice.arbitrationStartUrl(ID, handler, request("GET", ArbitrationStartAdvice.REPORT_DETAIL)))
                .isEqualTo("/ctx/arbitrations/new?type=REPORT&id=" + ID);
        verify(query).mayStart(eq(ArbitrationSubject.debrief(ID)), any());
        verify(query).mayStart(eq(ArbitrationSubject.report(ID)), any());
    }

    @Test
    void aUserWhoMayNotStartOneGetsNoButton() {
        when(query.mayStart(any(), any())).thenReturn(false);

        assertThat(advice.arbitrationStartUrl(ID, handler, request("GET", ArbitrationStartAdvice.DEBRIEF_DETAIL)))
                .isNull();
    }

    @Test
    void otherRequestsNeverAskTheUseCase() {
        assertThat(advice.arbitrationStartUrl(null, handler, request("GET", "/debriefs"))).isNull();
        assertThat(advice.arbitrationStartUrl(ID, handler, request("POST", ArbitrationStartAdvice.DEBRIEF_DETAIL)))
                .isNull();
        assertThat(advice.arbitrationStartUrl(ID, handler, request("GET", "/debriefs/{id}/edit"))).isNull();
        assertThat(advice.arbitrationStartUrl(ID, null, request("GET", ArbitrationStartAdvice.REPORT_DETAIL)))
                .isNull();
        verify(query, never()).mayStart(any(), any());
    }
}
