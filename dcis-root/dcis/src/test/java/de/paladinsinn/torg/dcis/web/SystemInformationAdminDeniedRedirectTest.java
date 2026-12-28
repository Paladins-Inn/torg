/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class SystemInformationAdminDeniedRedirectTest {
    private final SystemInformationPagesExceptionHandler handler = new SystemInformationPagesExceptionHandler();

    private static MockHttpServletRequest request(final String referer, final boolean htmx) {
        var request = new MockHttpServletRequest("GET", "/admin/system-information");
        if (referer != null) {
            request.addHeader(HttpHeaders.REFERER, referer);
        }
        if (htmx) {
            request.addHeader("HX-Request", "true");
        }
        return request;
    }

    @Test
    void aPageRequestGoesBackToTheLastPageWithTheNotice() {
        var response = new MockHttpServletResponse();

        assertThat(handler.forbidden(new SystemInformationAccessDeniedException("no"),
                request("http://localhost/operative", false), response)).isNull();

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo(Notice.ACCESS_DENIED_ADMIN.at("/operative"));
    }

    @Test
    void aPageRequestWithoutLastPageGoesHome() {
        var response = new MockHttpServletResponse();

        handler.forbidden(new SystemInformationAccessDeniedException("no"), request(null, false), response);

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo(Notice.ACCESS_DENIED_ADMIN.path());
    }

    @Test
    void anHtmxRequestStaysOnItsPageWithTheTrigger() {
        var response = new MockHttpServletResponse();

        handler.forbidden(new SystemInformationAccessDeniedException("no"), ToastContext.in(request(null, true)), response);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getHeader("HX-Trigger")).contains("\"code\":\"access-denied-admin\"");
    }

    @Test
    void theNoticeIsAWarningWithAMessageInEveryLanguage() {
        assertThat(Notice.ACCESS_DENIED_ADMIN.code()).isEqualTo("access-denied-admin");
        assertThat(Notice.ACCESS_DENIED_ADMIN.severity()).isEqualTo(Notice.Severity.WARNING);
        assertThat(Notice.ACCESS_DENIED_ADMIN.offersLogin()).isTrue();
    }
}
