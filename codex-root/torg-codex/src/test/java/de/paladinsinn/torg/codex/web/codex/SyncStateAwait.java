/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.security.DriveThruSessionSyncState;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.security.SyncStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Waits for the library sync state of a browser session (ADR-023, amendment 2026-12-15). The worker never writes the
 * session; a request of the session takes the run's state over in {@code LibrarySyncMergeFilter}. Waiting therefore
 * means performing reader requests with the session until the merged state shows.
 */
final class SyncStateAwait {

    /** Default time to wait for a sync state; the worker publishes final states at once. */
    static final Duration SYNC_WAIT = Duration.ofSeconds(10);
    /** Heartbeat interval of the test contexts that need batches to arrive quickly. */
    static final Duration FAST_HEARTBEAT = Duration.ofMillis(200);
    /** Stale timeout of the test contexts that need batches to arrive quickly. */
    static final Duration SHORT_STALE_TIMEOUT = Duration.ofSeconds(2);
    /** Property setting {@link #FAST_HEARTBEAT}. */
    static final String FAST_HEARTBEAT_PROPERTY = "drivethru.library.sync.heartbeat-interval=200ms";
    /** Property setting {@link #SHORT_STALE_TIMEOUT}. */
    static final String SHORT_STALE_TIMEOUT_PROPERTY = "drivethru.library.sync.stale-timeout=2s";

    private static final long PARK_NANOS = Duration.ofMillis(20).toNanos();

    private SyncStateAwait() {
    }

    /**
     * Performs home page requests with the session until its merged sync status is the expected one.
     *
     * @param mockMvc  MockMvc of the application
     * @param session  browser session
     * @param expected expected status
     * @return the session's sync state
     * @throws Exception when a request fails
     */
    static DriveThruSessionSyncState awaitSyncStatus(final MockMvc mockMvc, final MockHttpSession session,
                                                     final SyncStatus expected) throws Exception {
        long deadline = System.nanoTime() + SYNC_WAIT.toNanos();
        DriveThruSessionSyncState state = syncState(session);
        while (System.nanoTime() < deadline) {
            mockMvc.perform(get("/").session(session));
            state = syncState(session);
            if (state != null && state.status() == expected) {
                return state;
            }
            LockSupport.parkNanos(PARK_NANOS);
        }
        throw new AssertionError("Timed out waiting for " + expected + "; the session's sync state is " + state);
    }

    /**
     * Waits without requests until the condition holds, e.g. for this replica's run registry.
     *
     * @param description what is awaited
     * @param condition   condition
     */
    static void awaitCondition(final String description, final BooleanSupplier condition) {
        long deadline = System.nanoTime() + SYNC_WAIT.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            LockSupport.parkNanos(PARK_NANOS);
        }
        throw new AssertionError("Timed out waiting for " + description);
    }

    /**
     * Reads the session's sync state without a request.
     *
     * @param session browser session
     * @return the state, or {@code null}
     */
    static DriveThruSessionSyncState syncState(final MockHttpSession session) {
        return session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY) instanceof DriveThruSessionSyncState state
                ? state
                : null;
    }

    /**
     * Reads the publications the session owns without a request.
     *
     * @param session browser session
     * @return owned codex ids, empty without a DriveThruRPG sign-in
     */
    static List<String> ownedCodexIds(final MockHttpSession session) {
        return session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                instanceof SecurityContext context
                && context.getAuthentication() != null
                && context.getAuthentication().getPrincipal() instanceof DriveThruUserDetails details
                ? details.ownedCodexIds()
                : List.of();
    }
}
