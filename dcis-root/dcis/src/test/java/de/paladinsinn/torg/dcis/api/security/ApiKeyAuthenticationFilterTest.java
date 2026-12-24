/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The filter of the API keys (ADR-061): without the header it changes nothing, a valid key authenticates the request
 * with the roles and the identity of its profile, and every refused key answers 401 without reaching the chain.
 */
class ApiKeyAuthenticationFilterTest {
    private static final String KEY = "dcis_0000abcd_" + "A".repeat(43);
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000611");
    private static final UUID KEY_ID = UUID.fromString("00000000-0000-4000-8000-000000000612");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private final ApiKeyLogin login = mock(ApiKeyLogin.class);
    private final ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(login);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aRequestWithoutTheHeaderPassesUnchanged() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/operative");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(login, never()).authenticate(any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void aValidKeyAuthenticatesTheRequestWithTheProfile() throws Exception {
        when(login.authenticate(KEY)).thenReturn(Optional.of(new ApiKeySignIn(KEY_ID, "dcis_0000abcd", PROFILE,
                "syn-handler", ISSUER, "sub-syn-handler", Set.of(UserRole.HANDLER, UserRole.COMMANDER))));
        AtomicReference<Authentication> seen = new AtomicReference<>();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/user-profile/me");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, "  " + KEY + " ");

        filter.doFilter(request, new MockHttpServletResponse(),
                (req, res) -> seen.set(SecurityContextHolder.getContext().getAuthentication()));

        Authentication authentication = seen.get();
        assertThat(authentication).isInstanceOf(ApiKeyAuthenticationToken.class);
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo("syn-handler");
        assertThat(authentication.getCredentials()).isEqualTo("");
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_HANDLER", "ROLE_COMMANDER", UserProfileAuthority.AUTHORITY);
        assertThat(authentication.toString()).doesNotContain(KEY);
        assertThat(request.getSession(false)).isNull();

        OperativeCaller caller = new OperativeCallerFactory().from(authentication);
        assertThat(caller.profileId()).isEqualTo(PROFILE);
        assertThat(caller.roles()).containsExactlyInAnyOrder("HANDLER", "COMMANDER");
        assertThat(caller.hasIdentity(ISSUER, "sub-syn-handler")).isTrue();
    }

    @Test
    void aRefusedKeyAnswers401WithoutReachingTheChain() throws Exception {
        when(login.authenticate(KEY)).thenReturn(Optional.empty());
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/operative");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("ApiKey realm=\"dcis\"");
        assertThat(response.getContentAsString()).isEmpty();
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void aKeyTogetherWithAnAuthorizationHeaderIsRefused() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/operative");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer syn");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(login, never()).authenticate(any());
        verify(chain, never()).doFilter(any(), any());
    }
}
