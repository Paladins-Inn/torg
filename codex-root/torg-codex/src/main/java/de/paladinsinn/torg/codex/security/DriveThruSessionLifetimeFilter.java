/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Ends a browser session with a DriveThruRPG sign-in after at most {@link #MAX_LIFETIME} (ADR-064). The first request
 * of the session that carries the DriveThruRPG sign-in records the time; a request after the limit invalidates the
 * whole session, and the request continues as the anonymous free-tier reader. OpenID Connect sessions are not limited
 * here: they follow the session timeout of Spring Boot. The stateless reader API has no session and is not affected.
 */
@Slf4j
@RequiredArgsConstructor
public class DriveThruSessionLifetimeFilter extends OncePerRequestFilter {
    /** The longest lifetime of a DriveThruRPG sign-in in a browser session. */
    public static final Duration MAX_LIFETIME = Duration.ofHours(12);
    /** The session attribute with the time of the DriveThruRPG sign-in. */
    public static final String SIGNED_IN_AT = DriveThruSessionLifetimeFilter.class.getName() + ".signedInAt";

    @NonNull
    private final Clock clock;

    @Override
    protected void doFilterInternal(@org.springframework.lang.NonNull final HttpServletRequest request,
                                    @org.springframework.lang.NonNull final HttpServletResponse response,
                                    @org.springframework.lang.NonNull final FilterChain chain) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null && driveThruSignIn(session)) {
            expireOrRecord(session);
        }
        chain.doFilter(request, response);
    }

    /**
     * Reads the sign-in from the session attribute, not from the security context holder: loading the deferred
     * context here would fix the revision of the generation-aware repository before the header sign-in of this
     * request (ADR-023).
     */
    private static boolean driveThruSignIn(final HttpSession session) {
        try {
            return session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                    instanceof SecurityContext context
                    && context.getAuthentication() instanceof ApiKeyAuthenticationToken;
        } catch (IllegalStateException invalidated) {
            return false;
        }
    }

    private void expireOrRecord(final HttpSession session) {
        Instant now = clock.instant();
        try {
            if (!(session.getAttribute(SIGNED_IN_AT) instanceof Instant signedInAt)) {
                session.setAttribute(SIGNED_IN_AT, now);
                return;
            }
            if (now.isBefore(signedInAt.plus(MAX_LIFETIME))) {
                return;
            }
            session.invalidate();
        } catch (IllegalStateException invalidated) {
            // The session ended concurrently (sign-out); nothing to record.
            return;
        }
        SecurityContextHolder.clearContext();
        log.atInfo().addKeyValue("event.action", "drivethru-session-expired")
                .log("DriveThruRPG sign-in ended after the longest session lifetime.");
    }
}
