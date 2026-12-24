/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The rate limit of the API keys (ADR-061): a fixed window of one minute per key, counted in the memory of the pod; a
 * request above the limit answers 429 with {@code Retry-After} and never reaches the chain; a key without a limit is
 * never counted. All data is synthetic.
 */
class ApiKeyRateLimitTest {
    private static final String KEY = "dcis_0000abcd_" + "A".repeat(43);
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000611");
    private static final UUID KEY_ID = UUID.fromString("00000000-0000-4000-8000-000000000612");
    private static final Instant START = Instant.parse("2026-12-24T10:00:00Z");

    /** A clock that the test moves. */
    private static final class MovingClock extends Clock {
        private Instant now = START;

        void advance(final Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theLimiterAllowsTheLimitPerMinuteAndNamesTheWait() {
        MovingClock clock = new MovingClock();
        ApiKeyRateLimiter limiter = new ApiKeyRateLimiter(clock);

        assertThat(limiter.acquire(KEY_ID, 2)).isEmpty();
        clock.advance(Duration.ofSeconds(20));
        assertThat(limiter.acquire(KEY_ID, 2)).isEmpty();
        clock.advance(Duration.ofMillis(100));
        assertThat(limiter.acquire(KEY_ID, 2)).isEqualTo(OptionalLong.of(40));
        // Another key has a window of its own.
        assertThat(limiter.acquire(UUID.randomUUID(), 2)).isEmpty();
        clock.advance(Duration.ofMillis(39_850));
        assertThat(limiter.acquire(KEY_ID, 2)).as("the wait is at least one second").isEqualTo(OptionalLong.of(1));
        clock.advance(Duration.ofMillis(50));
        assertThat(limiter.acquire(KEY_ID, 2)).as("a new window starts").isEmpty();
        assertThat(limiter.tracked()).isEqualTo(2);
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyRateLimiter(null));
    }

    @Test
    void endedWindowsAreDroppedWhenManyKeysAreCounted() {
        MovingClock clock = new MovingClock();
        ApiKeyRateLimiter limiter = new ApiKeyRateLimiter(clock);
        for (int i = 0; i <= ApiKeyRateLimiter.SWEEP_THRESHOLD; i++) {
            limiter.acquire(UUID.randomUUID(), 1);
        }
        assertThat(limiter.tracked()).isEqualTo(ApiKeyRateLimiter.SWEEP_THRESHOLD + 1);

        clock.advance(Duration.ofSeconds(30));
        limiter.acquire(KEY_ID, 1);
        assertThat(limiter.tracked()).as("nothing ended yet").isEqualTo(ApiKeyRateLimiter.SWEEP_THRESHOLD + 2);

        clock.advance(ApiKeyRateLimiter.WINDOW);
        limiter.acquire(UUID.randomUUID(), 1);
        assertThat(limiter.tracked()).isEqualTo(1);
    }

    @Test
    void aRequestAboveTheLimitAnswers429WithRetryAfter() throws Exception {
        ApiKeyLogin login = mock(ApiKeyLogin.class);
        when(login.authenticate(KEY)).thenReturn(Optional.of(new ApiKeySignIn(KEY_ID, "dcis_0000abcd", PROFILE,
                "syn-handler", null, null, Set.of(UserRole.HANDLER), 1)));
        MovingClock clock = new MovingClock();
        ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(login, new ApiKeyRateLimiter(clock));
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletResponse first = call(filter, chain);
        assertThat(first.getStatus()).isEqualTo(200);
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
        ApiKeyLogin login = mock(ApiKeyLogin.class);
        when(login.authenticate(KEY)).thenReturn(Optional.of(new ApiKeySignIn(KEY_ID, "dcis_0000abcd", PROFILE,
                "syn-handler", null, null, Set.of(UserRole.HANDLER))));
        ApiKeyRateLimiter limiter = mock(ApiKeyRateLimiter.class);
        ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(login, limiter);
        FilterChain chain = mock(FilterChain.class);

        assertThat(call(filter, chain).getStatus()).isEqualTo(200);
        assertThat(call(filter, chain).getStatus()).isEqualTo(200);
        verify(limiter, never()).acquire(any(), org.mockito.ArgumentMatchers.anyInt());
        verify(chain, times(2)).doFilter(any(), any());
    }

    private static MockHttpServletResponse call(final ApiKeyAuthenticationFilter filter, final FilterChain chain)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/user-profile/me");
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }
}
