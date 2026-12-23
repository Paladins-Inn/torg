/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.Notice;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * The entry point of the UI for a request that needs a login: a page request leads to the home page with the
 * notification {@link Notice#LOGIN_REQUIRED}, which offers the login. Spring Security has saved the request before,
 * so the login returns to the requested page. Every other request, for example a static resource, answers
 * {@code 401 Unauthorized}. The REST API keeps its own entry point.
 */
public class LoginRequiredEntryPoint implements AuthenticationEntryPoint {
    @Override
    public void commence(final HttpServletRequest request, final HttpServletResponse response,
                         final AuthenticationException authException) {
        if (PageRequests.isPage(request)) {
            NoticeRedirects.send(request, response, Notice.LOGIN_REQUIRED, HttpStatus.UNAUTHORIZED);
        } else {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
        }
    }
}
