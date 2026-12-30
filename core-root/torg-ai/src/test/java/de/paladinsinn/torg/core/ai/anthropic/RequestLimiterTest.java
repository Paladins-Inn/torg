/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiException;
import de.paladinsinn.torg.core.ai.api.AiFailure;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestLimiterTest {
    /** A clock that the test moves. */
    private static final class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-12-31T10:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void aFurtherConcurrentRequestIsRefusedAtOnce() {
        RequestLimiter limiter = new RequestLimiter(1, 10, Clock.systemUTC());

        RequestLimiter.Permit first = limiter.acquire();
        assertThatThrownBy(limiter::acquire).isInstanceOf(AiException.class)
                .extracting(e -> ((AiException) e).failure()).isEqualTo(AiFailure.BUSY);
        first.close();
        limiter.acquire().close();
    }

    @Test
    void theHourlyLimitSlidesWithTheClockAndReleasesTheConcurrency() {
        MovableClock clock = new MovableClock();
        RequestLimiter limiter = new RequestLimiter(1, 2, clock);

        limiter.acquire().close();
        clock.now = clock.now.plus(Duration.ofMinutes(30));
        limiter.acquire().close();
        assertThatThrownBy(limiter::acquire).isInstanceOf(AiException.class)
                .extracting(e -> ((AiException) e).failure()).isEqualTo(AiFailure.HOURLY_LIMIT);

        clock.now = clock.now.plus(Duration.ofMinutes(30));
        RequestLimiter.Permit permit = limiter.acquire();
        assertThat(permit).isNotNull();
        permit.close();
    }

    @Test
    void theClockOfTheTestIsFixedToUtc() {
        MovableClock clock = new MovableClock();

        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
        assertThat(clock.withZone(ZoneId.of("Europe/Berlin"))).isSameAs(clock);
    }
}
