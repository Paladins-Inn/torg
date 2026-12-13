/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Registrations, rate limit and security scope of the Discord adapter (ADR-038, SE07, TR-004, TR-005).
 */
class DiscordSessionStateTest {

    private final AtomicLong nanos = new AtomicLong();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registrationsExpireAfterTheirTimeToLiveAndCanBeRemoved() {
        DiscordSessionRegistry registry = new DiscordSessionRegistry(Duration.ofHours(12), nanos::get);
        Authentication alice = new TestingAuthenticationToken("alice", null, "ROLE_sourcebook-aysle");

        registry.register("1", alice);

        assertThat(registry.find("1")).contains(alice);
        assertThat(registry.find("2")).isEmpty();
        assertThat(registry.size()).isEqualTo(1);

        nanos.addAndGet(Duration.ofHours(12).plusSeconds(1).toNanos());
        assertThat(registry.find("1")).isEmpty();
        assertThat(registry.size()).isZero();

        registry.register("1", alice);
        assertThat(registry.remove("1")).isTrue();
        assertThat(registry.remove("1")).isFalse();
        assertThat(registry.find("1")).isEmpty();
    }

    @Test
    void rateLimiterAllowsTheConfiguredCommandsPerMinutePerUser() {
        DiscordRateLimiter limiter = new DiscordRateLimiter(2, nanos::get);

        assertThat(limiter.tryAcquire("1")).isTrue();
        assertThat(limiter.tryAcquire("1")).isTrue();
        assertThat(limiter.tryAcquire("1")).isFalse();
        assertThat(limiter.tryAcquire("2")).isTrue();

        nanos.addAndGet(Duration.ofMinutes(1).plusSeconds(1).toNanos());
        assertThat(limiter.tryAcquire("1")).isTrue();
    }

    @Test
    void securityScopeSetsOnlyTheRequesterAndAlwaysClears() {
        Authentication alice = new TestingAuthenticationToken("alice", null, "ROLE_sourcebook-aysle");
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("leaked", null, "ROLE_everything"));

        Authentication seen = DiscordSecurityScope.callAs(Optional.of(alice),
                () -> SecurityContextHolder.getContext().getAuthentication());
        Authentication anonymous = DiscordSecurityScope.callAs(Optional.empty(),
                () -> SecurityContextHolder.getContext().getAuthentication());

        assertThat(seen).isSameAs(alice);
        assertThat(anonymous).as("unregistered users run without the previous thread identity").isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void securityScopeClearsTheContextWhenTheWorkFails() {
        Authentication alice = new TestingAuthenticationToken("alice", null);

        assertThatThrownBy(() -> DiscordSecurityScope.callAs(Optional.of(alice), () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void taskDecoratorStartsAndEndsEveryTaskWithAnEmptyContext() {
        AtomicReference<Authentication> seenInTask = new AtomicReference<>();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("leaked", null));

        DiscordSecurityScope.clearingTaskDecorator().decorate(() -> {
            seenInTask.set(SecurityContextHolder.getContext().getAuthentication());
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("task", null));
        }).run();

        assertThat(seenInTask.get()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        Runnable failing = DiscordSecurityScope.clearingTaskDecorator().decorate(() -> {
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("task", null));
            throw new IllegalStateException("boom");
        });
        assertThatThrownBy(failing::run).isInstanceOf(IllegalStateException.class);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
