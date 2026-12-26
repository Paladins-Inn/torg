/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;

/**
 * Applies {@link ProfileSessionState} to each request of a web security filter chain (ADR-064). An application adds it
 * to its chain before the authorization, for example
 * {@code http.addFilterBefore(new ProfileSessionStateFilter(state), AuthorizationFilter.class)}. It sets a new
 * security context for the request only, so the session keeps the context of the login.
 */
public class ProfileSessionStateFilter extends OncePerRequestFilter {
    private final ProfileSessionState state;
    private final SecurityContextHolderStrategy contexts = SecurityContextHolder.getContextHolderStrategy();

    /**
     * @param state the check of the state of the profiles.
     */
    public ProfileSessionStateFilter(final ProfileSessionState state) {
        this.state = Objects.requireNonNull(state, "state");
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        Authentication authentication = contexts.getContext().getAuthentication();
        Authentication current = state.current(authentication);
        if (current != authentication) {
            SecurityContext context = contexts.createEmptyContext();
            context.setAuthentication(current);
            contexts.setContext(context);
        }
        chain.doFilter(request, response);
    }
}
