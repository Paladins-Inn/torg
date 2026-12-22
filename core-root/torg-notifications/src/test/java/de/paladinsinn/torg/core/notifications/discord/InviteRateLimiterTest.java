/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InviteRateLimiterTest {
    private Instant now = Instant.parse("2026-12-21T10:00:00Z");
    private final Clock clock = new Clock() {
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
    };

    @Test
    void limitsEachCallerOfEachTenantWithinTheWindow() {
        var limiter = new InviteRateLimiter(2, Duration.ofMinutes(10), clock);
        limiter.acquire("faction-a", "caller-1");
        limiter.acquire("faction-a", "caller-1");
        assertThatThrownBy(() -> limiter.acquire("faction-a", "caller-1"))
                .isInstanceOf(InviteLimitExceededException.class);
        assertThatCode(() -> limiter.acquire("faction-a", "caller-2")).doesNotThrowAnyException();
        assertThatCode(() -> limiter.acquire("faction-b", "caller-1")).doesNotThrowAnyException();

        now = now.plus(Duration.ofMinutes(10));
        assertThatCode(() -> limiter.acquire("faction-a", "caller-1")).doesNotThrowAnyException();
    }
}
