/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;

/**
 * The CSRF token of the current request for the forms and for the shared script {@code /torg/js/csrf.js} of the HTMX
 * requests.
 *
 * @param parameterName the form field name.
 * @param headerName    the request header name.
 * @param token         the (masked) token value.
 */
public record CsrfViewModel(String parameterName, String headerName, String token) {
    /**
     * @param request the current request.
     * @return the token, or {@code null} if CSRF protection is not active on the request.
     */
    public static CsrfViewModel fromRequest(final HttpServletRequest request) {
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken csrfToken
                && csrfToken.getToken() != null) {
            return new CsrfViewModel(csrfToken.getParameterName(), csrfToken.getHeaderName(), csrfToken.getToken());
        }
        return null;
    }
}
