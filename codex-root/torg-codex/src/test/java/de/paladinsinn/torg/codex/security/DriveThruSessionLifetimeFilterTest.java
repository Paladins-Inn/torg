/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A DriveThruRPG sign-in lasts at most 12 hours in a browser session (ADR-064); other sign-ins are not limited. */
class DriveThruSessionLifetimeFilterTest {
    private static final Instant SIGN_IN = Instant.parse("2026-12-25T08:00:00Z");

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static SecurityContext driveThruContext() {
        return new SecurityContextImpl(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(new DrivethruToken(), List.of("core-rulebook"))));
    }

    /** The DriveThruRPG sign-in in the session and in the holder of the request. */
    private static void signInWithDriveThru(final HttpSession session) {
        SecurityContext context = driveThruContext();
        session.setAttribute(CONTEXT, context);
        SecurityContextHolder.setContext(context);
    }

    private static final String CONTEXT = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

    private static MockHttpServletRequest request(final HttpSession session) {
        var request = new MockHttpServletRequest();
        request.setSession(session);
        return request;
    }

    private static void run(final Instant now, final MockHttpServletRequest request) throws Exception {
        new DriveThruSessionLifetimeFilter(Clock.fixed(now, ZoneOffset.UTC))
                .doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    @Test
    void theFirstRequestRecordsTheSignInAndTheSessionLastsTwelveHours() throws Exception {
        var session = new MockHttpSession();
        signInWithDriveThru(session);

        run(SIGN_IN, request(session));
        run(SIGN_IN.plus(DriveThruSessionLifetimeFilter.MAX_LIFETIME).minusSeconds(1), request(session));

        assertThat(session.getAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT)).isEqualTo(SIGN_IN);
        assertThat(session.isInvalid()).isFalse();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }

    @Test
    void afterTwelveHoursTheWholeSessionEnds() throws Exception {
        var session = new MockHttpSession();
        signInWithDriveThru(session);
        session.setAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT, SIGN_IN);

        run(SIGN_IN.plus(DriveThruSessionLifetimeFilter.MAX_LIFETIME), request(session));

        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void otherSignInsAndRequestsWithoutSessionAreNotLimited() throws Exception {
        var session = new MockHttpSession();
        session.setAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT, SIGN_IN);
        session.setAttribute(CONTEXT, new SecurityContextImpl(new TestingAuthenticationToken("oidc", null)));

        run(SIGN_IN.plusSeconds(86_400), request(session));
        session.setAttribute(CONTEXT, "foreign");
        run(SIGN_IN.plusSeconds(86_400), request(session));
        run(SIGN_IN.plusSeconds(86_400), new MockHttpServletRequest());

        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    void anOidcSignInWithTheLibraryOfTheProfileKeyFollowsTheSessionTimeoutOnly() throws Exception {
        var idToken = new org.springframework.security.oauth2.core.oidc.OidcIdToken("id", SIGN_IN,
                SIGN_IN.plusSeconds(60), java.util.Map.of("sub", "s"));
        var oidc = new org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken(
                new org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser(List.of(), idToken), List.of(),
                "sso");
        var session = new MockHttpSession();
        session.setAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT, SIGN_IN);
        session.setAttribute(CONTEXT, new SecurityContextImpl(
                de.paladinsinn.torg.codex.api.security.CodexReaderOidcAuthentication.of(oidc,
                        new DriveThruUserDetails(new DrivethruToken(), List.of("core-rulebook")))));

        run(SIGN_IN.plusSeconds(86_400), request(session));

        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    void aSessionThatEndedConcurrentlyIsLeftAlone() throws Exception {
        SecurityContextHolder.setContext(driveThruContext());
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute(CONTEXT)).thenReturn(driveThruContext());
        when(session.getAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT)).thenReturn(null);
        doThrow(new IllegalStateException("invalidated")).when(session)
                .setAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT, SIGN_IN);
        var request = mock(jakarta.servlet.http.HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(session);
        when(request.getAttribute(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        when(request.getDispatcherType()).thenReturn(jakarta.servlet.DispatcherType.REQUEST);

        new DriveThruSessionLifetimeFilter(Clock.fixed(SIGN_IN, ZoneOffset.UTC))
                .doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }

    @Test
    void anInvalidatedSessionIsNoDriveThruSignIn() throws Exception {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute(CONTEXT)).thenThrow(new IllegalStateException("invalidated"));
        var request = mock(jakarta.servlet.http.HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(session);
        when(request.getDispatcherType()).thenReturn(jakarta.servlet.DispatcherType.REQUEST);
        var chain = new MockFilterChain();

        new DriveThruSessionLifetimeFilter(Clock.fixed(SIGN_IN, ZoneOffset.UTC))
                .doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }
}
