/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Additional unit tests for {@link ApiKeyAuthenticationFilter} header authentication, error mapping, and
 * session-aware routing between browser and {@code /api/**} requests.
 */
class ApiKeyAuthenticationFilterCoverageTest {

    private static final String API_KEY = "secret-api-key";
    private static final String HEADER = ApiKeyAuthenticationFilter.API_KEY_PREFIX + "  " + API_KEY + " ";
    private static final int UNAUTHORIZED = 401;
    private static final int UNAVAILABLE = 503;

    private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    private final ApiKeySessionAuthentication sessionAuthentication = mock(ApiKeySessionAuthentication.class);
    private final FilterChain filterChain = mock(FilterChain.class);
    private final ApiKeyAuthenticationFilter subject = new ApiKeyAuthenticationFilter(authenticationManager);
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void nonApiKeyAuthorizationSchemeFallsBackToAnonymousFreeTier() throws Exception {
        MockHttpServletRequest request = request("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer something");

        subject.doFilter(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isInstanceOf(AnonymousAuthenticationToken.class);
        assertThat(names(authentication.getAuthorities())).containsExactly("ROLE_core-rulebook");
        verifyNoInteractions(authenticationManager);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void statelessHeaderAuthenticationInstallsOwnerAuthorities() throws Exception {
        MockHttpServletRequest request = request("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(CORE, AYSLE);
        when(authenticationManager.authenticate(argThat(rawKey(API_KEY)))).thenReturn(owner);

        subject.doFilter(request, response, filterChain);

        Authentication installed = SecurityContextHolder.getContext().getAuthentication();
        assertThat(installed).isSameAs(owner);
        assertThat(names(installed.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        assertThat(request.getSession(false)).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void invalidKeyReturnsUnauthorizedAndClearsContext() throws Exception {
        MockHttpServletRequest request = request("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        SecurityContextHolder.getContext().setAuthentication(SecurityTestFixtures.authenticated(CORE));
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        subject.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(UNAUTHORIZED);
        assertThat(response.getErrorMessage()).isEqualTo("Invalid DriveThruRPG API key.");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(filterChain);
    }

    @Test
    void upstreamOutageReturnsServiceUnavailableAndClearsContext() throws Exception {
        MockHttpServletRequest request = request("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        SecurityContextHolder.getContext().setAuthentication(SecurityTestFixtures.authenticated(CORE));
        when(authenticationManager.authenticate(any())).thenThrow(new AuthenticationServiceException("down"));

        subject.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(UNAVAILABLE);
        assertThat(response.getErrorMessage()).isEqualTo("DriveThruRPG is temporarily unavailable.");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(filterChain);
    }

    @Test
    void sessionAwareFailureDelegatesClearingToSessionAuthentication() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        MockHttpServletRequest request = request("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        when(sessionAuthentication.authenticate(API_KEY, request, response))
                .thenThrow(new BadCredentialsException("bad"));

        subject.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(UNAUTHORIZED);
        verify(sessionAuthentication).clear(request, response);
        verifyNoInteractions(filterChain);
    }

    @Test
    void browserRouteUsesSessionAuthentication() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        MockHttpServletRequest request = request("/apidocs");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(CORE);
        when(sessionAuthentication.authenticate(API_KEY, request, response)).thenReturn(owner);

        subject.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
        verifyNoInteractions(authenticationManager);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void apiRouteWithoutSessionStaysStateless() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(CORE);
        when(authenticationManager.authenticate(argThat(rawKey(API_KEY)))).thenReturn(owner);

        for (String uri : new String[] {"/api", "/api/publications"}) {
            MockHttpServletRequest request = request(uri);
            request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);

            subject.doFilter(request, response, filterChain);

            assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
            assertThat(request.getSession(false)).isNull();
            SecurityContextHolder.clearContext();
        }
        verify(sessionAuthentication, never()).authenticate(any(), any(), any());
        verify(sessionAuthentication, never()).authenticateHeaderWithExistingSession(any(), any());
    }

    @Test
    void apiRouteWithExistingSessionUsesHeaderSessionResolution() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        MockHttpServletRequest request = request("/codex/api/publications");
        request.setContextPath("/codex");
        request.setSession(new MockHttpSession());
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(AYSLE);
        when(sessionAuthentication.authenticateHeaderWithExistingSession(API_KEY, request)).thenReturn(owner);

        subject.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void contextPathNotPrefixingUriIsMatchedOnRawUri() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        MockHttpServletRequest request = request("/api/publications");
        request.setContextPath("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(CORE);
        when(authenticationManager.authenticate(any())).thenReturn(owner);

        subject.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
        verify(sessionAuthentication, never()).authenticate(any(), any(), any());
    }

    @Test
    void contextPathOnlyRequestIsBrowserRoute() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        MockHttpServletRequest request = request("/codex/apix");
        request.setContextPath("/codex");
        request.addHeader(HttpHeaders.AUTHORIZATION, HEADER);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(CORE);
        when(sessionAuthentication.authenticate(API_KEY, request, response)).thenReturn(owner);

        subject.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void missingUriOrContextPathIsHandledAsBrowserRoute() throws Exception {
        subject.setSessionAuthentication(sessionAuthentication);
        ApiKeyAuthenticationToken owner = SecurityTestFixtures.authenticated(CORE);
        when(sessionAuthentication.authenticate(any(), any(), any())).thenReturn(owner);

        HttpServletRequest withoutUri = mock(HttpServletRequest.class);
        when(withoutUri.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(HEADER);
        when(withoutUri.getRequestURI()).thenReturn(null);
        HttpServletRequest withoutContextPath = mock(HttpServletRequest.class);
        when(withoutContextPath.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(HEADER);
        when(withoutContextPath.getRequestURI()).thenReturn("/codex");
        when(withoutContextPath.getContextPath()).thenReturn(null);

        subject.doFilter(withoutUri, response, filterChain);
        SecurityContextHolder.clearContext();
        subject.doFilter(withoutContextPath, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
        verify(sessionAuthentication).authenticate(API_KEY, withoutUri, response);
        verify(sessionAuthentication).authenticate(API_KEY, withoutContextPath, response);
        verifyNoInteractions(authenticationManager);
    }

    private static MockHttpServletRequest request(final String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.setRequestURI(uri);
        return request;
    }

    private static org.mockito.ArgumentMatcher<Authentication> rawKey(final String key) {
        return authentication -> authentication instanceof ApiKeyAuthenticationToken token
                && !token.isAuthenticated()
                && key.equals(token.getPrincipal());
    }
}
