/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The limit of commands per Discord user and minute.
 */
class DiscordRateLimiterTest {
    private static final Instant START = Instant.parse("2026-12-26T10:00:00Z");

    /** A clock that the test moves. */
    private static final class MovableClock extends Clock {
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

    private final MovableClock clock = new MovableClock();

    @Test
    void allowsTheLimitAndRefusesTheNextCommandOfTheSameUser() {
        DiscordRateLimiter limiter = new DiscordRateLimiter(2, clock);

        assertThat(limiter.tryAcquire("u1")).isTrue();
        assertThat(limiter.tryAcquire("u1")).isTrue();
        assertThat(limiter.tryAcquire("u1")).isFalse();
        assertThat(limiter.tryAcquire("u2")).as("another user has its own window").isTrue();
    }

    @Test
    void startsANewWindowAfterOneMinute() {
        DiscordRateLimiter limiter = new DiscordRateLimiter(1, clock);
        assertThat(limiter.tryAcquire("u1")).isTrue();
        assertThat(limiter.tryAcquire("u1")).isFalse();

        clock.advance(Duration.ofSeconds(59));
        assertThat(limiter.tryAcquire("u1")).isFalse();

        clock.advance(Duration.ofSeconds(1));
        assertThat(limiter.tryAcquire("u1")).isTrue();
    }

    @Test
    void dropsExpiredWindowsOfManyUsers() {
        DiscordRateLimiter limiter = new DiscordRateLimiter(1, clock);
        for (int user = 0; user < 1000; user++) {
            assertThat(limiter.tryAcquire("old-" + user)).isTrue();
        }
        clock.advance(Duration.ofMinutes(2));

        // The first command after the pruning threshold removes the expired windows; the old users start afresh.
        assertThat(limiter.tryAcquire("new")).isTrue();
        assertThat(limiter.tryAcquire("old-1")).isTrue();
    }
}
