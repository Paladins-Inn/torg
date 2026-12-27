/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;

/**
 * Saves the page of origin of an OpenID Connect (OIDC) login (ADR-064). The application adds the filter to its web chain
 * before the redirect to the identity provider, for example
 * {@code http.addFilterBefore(new LoginReturnToFilter(start, pages), OAuth2AuthorizationRequestRedirectFilter.class)}.
 * On a request of the start of the login with a valid parameter {@value LoginReturnTo#PARAMETER}, it stores the page as
 * the saved request of the session ({@link LoginReturnTo#save}); the success handler of the login then returns to it.
 */
@Slf4j
public class LoginReturnToFilter extends OncePerRequestFilter {
    private final RequestMatcher start;
    private final LoginReturnTo pages;

    /**
     * @param start the requests of the start of the login, for example {@code /oauth2/authorization/*}.
     * @param pages the rules of the pages of the application.
     */
    public LoginReturnToFilter(final RequestMatcher start, final LoginReturnTo pages) {
        this.start = Objects.requireNonNull(start, "start");
        this.pages = Objects.requireNonNull(pages, "pages");
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        if (start.matches(request) && request.getParameter(LoginReturnTo.PARAMETER) != null
                && !pages.save(request)) {
            log.atInfo().addKeyValue("event.action", "sso-login-return-to").addKeyValue("event.outcome", "failure")
                    .log("Ignored an invalid page of origin of the login.");
        }
        chain.doFilter(request, response);
    }
}
