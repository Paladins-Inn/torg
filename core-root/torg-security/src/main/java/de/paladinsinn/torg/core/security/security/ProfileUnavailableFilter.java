/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;

/**
 * Answers a request with status 503 whose bearer token is valid but whose user profile is not available (ADR-064), so
 * that an outage does not look like a refusal of the user. An application adds it to the chain of its REST API before
 * the filter of the bearer tokens:
 * {@code http.addFilterBefore(new ProfileUnavailableFilter(), BearerTokenAuthenticationFilter.class)}. Without it, the
 * request fails with status 500.
 */
public class ProfileUnavailableFilter extends OncePerRequestFilter {
    /** The seconds after which a client may try again. */
    static final String RETRY_AFTER_SECONDS = "60";

    private final AuthenticationFailureHandler answer;

    /** Answers without a body. */
    public ProfileUnavailableFilter() {
        this((request, response, failure) -> response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE));
    }

    /**
     * @param answer writes the answer with status 503; the header {@code Retry-After} is already set.
     */
    public ProfileUnavailableFilter(final AuthenticationFailureHandler answer) {
        this.answer = Objects.requireNonNull(answer, "answer");
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } catch (ProfileUnavailableException unavailable) {
            response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
            answer.onAuthenticationFailure(request, response, unavailable);
        }
    }
}
