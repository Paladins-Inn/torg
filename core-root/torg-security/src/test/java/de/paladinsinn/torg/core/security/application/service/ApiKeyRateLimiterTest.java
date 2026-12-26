/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.MovingClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.OptionalLong;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The rate limit of the API keys (ADR-061): a fixed window of one minute per key, counted in the memory of the pod.
 * Adapted from the limiter tests of the DCIS test {@code ApiKeyRateLimitTest}; its filter tests belong to the security
 * adapter. All data is synthetic.
 */
class ApiKeyRateLimiterTest {
    private static final UUID KEY_ID = UUID.fromString("00000000-0000-4000-8000-000000000612");

    @Test
    void theLimiterAllowsTheLimitPerMinuteAndNamesTheWait() {
        MovingClock clock = new MovingClock();
        ApiKeyRateLimiter limiter = new ApiKeyRateLimiter(clock);

        assertThat(limiter.acquire(KEY_ID, 2)).isEmpty();
        clock.advance(Duration.ofSeconds(20));
        assertThat(limiter.acquire(KEY_ID, 2)).isEmpty();
        clock.advance(Duration.ofMillis(100));
        assertThat(limiter.acquire(KEY_ID, 2)).isEqualTo(OptionalLong.of(40));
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
}
