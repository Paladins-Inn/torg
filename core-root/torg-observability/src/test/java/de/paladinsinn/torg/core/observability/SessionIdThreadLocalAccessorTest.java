/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.observability;

import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ContextSnapshot;
import io.micrometer.context.ContextSnapshotFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Worker threads take the log field {@code sessionId} of the thread that started them (ADR-022).
 */
class SessionIdThreadLocalAccessorTest {
    private final SessionIdThreadLocalAccessor accessor = new SessionIdThreadLocalAccessor();

    @BeforeEach
    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void readsAndWritesTheSessionIdOfTheMdc() {
        accessor.setValue("session-a");
        assertThat(MDC.get("sessionId")).isEqualTo("session-a");
        assertThat(accessor.getValue()).isEqualTo("session-a");

        accessor.setValue();
        assertThat(MDC.get("sessionId")).isNull();
        assertThat(accessor.getValue()).isNull();
    }

    @Test
    void hasItsOwnKey() {
        assertThat(accessor.key()).isEqualTo(SessionIdThreadLocalAccessor.CONTEXT_KEY);
    }

    @Test
    void isRegisteredInTheGlobalContextRegistry() {
        assertThat(ContextRegistry.getInstance().getThreadLocalAccessors())
                .anySatisfy(registered -> assertThat(registered).isInstanceOf(SessionIdThreadLocalAccessor.class));
    }

    @Test
    void workerThreadTakesTheSessionIdOfTheCallerAndClearsItAfterwards() throws Exception {
        MDC.put("sessionId", "session-of-the-caller");
        ContextSnapshot snapshot = ContextSnapshotFactory.builder().build().captureAll();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            String inside = CompletableFuture.supplyAsync(() -> {
                try (ContextSnapshot.Scope ignored = snapshot.setThreadLocals()) {
                    return MDC.get("sessionId");
                }
            }, worker).get();
            String afterwards = CompletableFuture.supplyAsync(() -> MDC.get("sessionId"), worker).get();

            assertThat(inside).isEqualTo("session-of-the-caller");
            assertThat(afterwards).isNull();
        } finally {
            worker.shutdownNow();
        }
    }
}
