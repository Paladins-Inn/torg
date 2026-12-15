/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The library sync worker and its heartbeat/watchdog scheduler run for a reader, never as the reader (constitution,
 * section II; ADR-023, amendment 2026-12-15): every task starts with an empty {@code SecurityContext} and leaves
 * none behind, while the caller's other thread-local context is still propagated.
 */
class NotificationConfigurationSyncTest {

    private static final int TIMEOUT_SECONDS = 5;

    private final NotificationConfiguration configuration = new NotificationConfiguration();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void decoratedTaskSeesNoSecurityContextAndLeavesNoneBehind() {
        signInCaller();
        List<String> propagated = new ArrayList<>();
        TaskDecorator propagating = task -> {
            propagated.add("propagated");
            return task;
        };
        AtomicReference<Authentication> seen = new AtomicReference<>(caller());

        Runnable decorated = NotificationConfiguration.withoutSecurityContext(propagating).decorate(() -> {
            seen.set(SecurityContextHolder.getContext().getAuthentication());
            SecurityContextHolder.getContext().setAuthentication(caller());
        });
        decorated.run();

        assertThat(propagated).containsExactly("propagated");
        assertThat(seen.get()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void failingTaskStillLeavesNoSecurityContextBehind() {
        Runnable decorated = NotificationConfiguration.withoutSecurityContext(task -> task).decorate(() -> {
            SecurityContextHolder.getContext().setAuthentication(caller());
            throw new IllegalStateException("worker failed");
        });

        assertThatThrownBy(decorated::run).hasMessage("worker failed");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void syncExecutorRunsWorkersWithoutTheCallersSecurityContext() throws Exception {
        ThreadPoolTaskExecutor executor = configuration.drivethruSyncExecutor(0, 0);
        try {
            assertThat(executor.getCorePoolSize()).isEqualTo(1);
            assertThat(executor.getMaxPoolSize()).isEqualTo(1);
            assertThat(executor.getQueueCapacity()).isEqualTo(1);
            assertThat(executor.getThreadNamePrefix()).isEqualTo("drivethru-sync-");
            signInCaller();

            Authentication seen = executor.submit(() -> SecurityContextHolder.getContext().getAuthentication())
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertThat(seen).isNull();
            assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void syncSchedulerRunsHeartbeatsWithoutTheCallersSecurityContext() throws Exception {
        ThreadPoolTaskScheduler scheduler = configuration.drivethruSyncScheduler();
        try {
            assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(2);
            assertThat(scheduler.getThreadNamePrefix()).isEqualTo("drivethru-sync-heartbeat-");
            signInCaller();
            CompletableFuture<Authentication> seen = new CompletableFuture<>();

            scheduler.schedule(() -> seen.complete(SecurityContextHolder.getContext().getAuthentication()),
                    Instant.now());

            assertThat(seen.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isNull();
        } finally {
            scheduler.shutdown();
        }
    }

    private static void signInCaller() {
        SecurityContextHolder.getContext().setAuthentication(caller());
    }

    private static Authentication caller() {
        return new TestingAuthenticationToken("reader", null, "ROLE_core-rulebook");
    }
}
