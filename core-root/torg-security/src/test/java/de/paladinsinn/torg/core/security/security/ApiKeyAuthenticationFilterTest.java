/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The filter of the API keys (ADR-061, ADR-064), adapted from the DCIS tests {@code ApiKeyAuthenticationFilterTest} and
 * {@code ApiKeyRateLimitTest}: without the header it changes nothing, a valid key authenticates the request with the
 * roles and the identity of its profile, every refused key answers 401 without reaching the chain, and a used-up rate
 * limit answers 429. All data is synthetic.
 */
class ApiKeyAuthenticationFilterTest {
    private static final String KEY = "codex_0000abcd_" + "A".repeat(43);
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000611");
    private static final UUID KEY_ID = UUID.fromString("00000000-0000-4000-8000-000000000612");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private final ApiKeyLogin login = mock(ApiKeyLogin.class);
    private final MovingClock clock = new MovingClock();
    private final ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilterFactory(login,
            new ApiKeyRateLimiter(clock), Fixtures.catalogue(), "syn-codex").create();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static ApiKeySignIn signIn(final int rateLimit) {
        return new ApiKeySignIn(KEY_ID, "codex_0000abcd", PROFILE, "syn-chief", ISSUER, "sub-syn-chief",
                Set.of(Fixtures.CHIEF, Fixtures.EDITOR_A, "unknown"), rateLimit);
    }

    @Test
    void aRequestWithoutTheHeaderPassesUnchanged() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/catalog");
        // The DriveThruRPG key of a reader of the Torg Codex is no profile API key.
        request.addHeader(HttpHeaders.AUTHORIZATION, "ApiKey syn-drivethru-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(login, never()).authenticate(any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void aValidKeyAuthenticatesTheRequestWithTheProfile() throws Exception {
        when(login.authenticate(KEY)).thenReturn(Optional.of(signIn(-1)));
        AtomicReference<Authentication> seen = new AtomicReference<>();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/catalog");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, "  " + KEY + " ");

        filter.doFilter(request, new MockHttpServletResponse(),
                (req, res) -> seen.set(SecurityContextHolder.getContext().getAuthentication()));

        Authentication authentication = seen.get();
        assertThat(authentication).isInstanceOf(ApiKeyAuthenticationToken.class);
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo("syn-chief");
        assertThat(authentication.getCredentials()).isEqualTo("");
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .as("an unknown role grants nothing")
                .containsExactly("ROLE_CHIEF_EDITOR", "ROLE_EDITOR_SYN-A", UserProfileAuthority.AUTHORITY);
        assertThat(authentication.toString()).doesNotContain(KEY);
        assertThat(request.getSession(false)).isNull();

        SecurityCaller caller = new SecurityCallerFactory(Fixtures.catalogue()).from(authentication);
        assertThat(caller.profileId()).isEqualTo(PROFILE);
        assertThat(caller.roles()).containsExactlyInAnyOrder(Fixtures.CHIEF, Fixtures.EDITOR_A);
        assertThat(caller.hasIdentity(ISSUER, "sub-syn-chief")).isTrue();
    }

    @Test
    void aRefusedKeyAnswers401WithoutReachingTheChain() throws Exception {
        when(login.authenticate(KEY)).thenReturn(Optional.empty());
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/catalog");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("ApiKey realm=\"syn-codex\"");
        assertThat(response.getContentAsString()).isEmpty();
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void aKeyTogetherWithAnAuthorizationHeaderIsRefused() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/catalog");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
        request.addHeader(HttpHeaders.AUTHORIZATION, "ApiKey syn-drivethru-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(login, never()).authenticate(any());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void aRequestAboveTheLimitAnswers429WithRetryAfter() throws Exception {
        when(login.authenticate(KEY)).thenReturn(Optional.of(signIn(1)));
        FilterChain chain = mock(FilterChain.class);

        assertThat(call(filter, chain).getStatus()).isEqualTo(200);
        verify(chain, times(1)).doFilter(any(), any());

        clock.advance(Duration.ofSeconds(15));
        MockHttpServletResponse second = call(filter, chain);
        assertThat(second.getStatus()).isEqualTo(429);
        assertThat(second.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("45");
        assertThat(second.getContentAsString()).isEmpty();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain, times(1)).doFilter(any(), any());
    }

    @Test
    void aKeyWithoutALimitIsNeverCounted() throws Exception {
        when(login.authenticate(KEY)).thenReturn(Optional.of(signIn(0)));
        ApiKeyRateLimiter limiter = mock(ApiKeyRateLimiter.class);
        ApiKeyAuthenticationFilter unlimited = new ApiKeyAuthenticationFilter(login, limiter, Fixtures.catalogue(),
                "syn-codex");
        FilterChain chain = mock(FilterChain.class);

        assertThat(call(unlimited, chain).getStatus()).isEqualTo(200);
        assertThat(call(unlimited, chain).getStatus()).isEqualTo(200);
        verify(limiter, never()).acquire(any(), anyInt());
        verify(chain, times(2)).doFilter(any(), any());
    }

    @Test
    void theCollaboratorsAndAValidRealmAreRequired() {
        ApiKeyRateLimiter limiter = new ApiKeyRateLimiter(clock);
        var catalogue = Fixtures.catalogue();

        assertThatNullPointerException().isThrownBy(() -> new ApiKeyAuthenticationFilterFactory(null, limiter,
                catalogue, "r"));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyAuthenticationFilterFactory(login, null,
                catalogue, "r"));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyAuthenticationFilterFactory(login, limiter,
                null, "r"));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyAuthenticationFilter(null, limiter,
                catalogue, "r"));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyAuthenticationFilter(login, null,
                catalogue, "r"));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyAuthenticationFilter(login, limiter,
                null, "r"));
        for (String realm : new String[] {null, "", "syn \"codex\"", "x".repeat(65)}) {
            assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyAuthenticationFilterFactory(login,
                    limiter, catalogue, realm));
        }
        ApiKeyAuthenticationFilterFactory factory = new ApiKeyAuthenticationFilterFactory(login, limiter, catalogue,
                "torg-codex");
        assertThat(factory.create()).as("each chain gets a filter of its own").isNotSameAs(factory.create());
    }

    private static MockHttpServletResponse call(final ApiKeyAuthenticationFilter filter, final FilterChain chain)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/catalog");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }
}
