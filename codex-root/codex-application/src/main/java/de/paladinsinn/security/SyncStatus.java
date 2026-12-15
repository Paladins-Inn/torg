/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

/**
 * Lifecycle status of an interactive session's asynchronous DriveThruRPG library synchronization.
 */
public enum SyncStatus {
    /** No synchronization needed (cache hit at sign-in). */
    IDLE,
    /** The worker loads the library and sends heartbeats. */
    RUNNING,
    /** The whole library was loaded. */
    COMPLETED,
    /** Loading failed; the reader may reload the library. */
    FAILED,
    /** The DriveThruRPG token could not be renewed; the reader must sign in again. */
    REAUTH_REQUIRED,
    /** No heartbeat within the stale timeout; the next request of the session restarts the run (ADR-023). */
    INTERRUPTED,
    /** The reader cancelled the run; the worker has not confirmed yet. */
    CANCEL_REQUESTED,
    /** The run was cancelled; the publication roles found by it were removed. */
    CANCELLED;

    /**
     * Tells whether the run is still loading or waiting for a restart.
     *
     * @return {@code true} for {@link #RUNNING} and {@link #INTERRUPTED}
     */
    public boolean isActive() {
        return this == RUNNING || this == INTERRUPTED;
    }

    /**
     * Tells whether the run has ended and no further heartbeat is expected.
     *
     * @return {@code true} for completed, failed, sign-in required and cancelled runs
     */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == REAUTH_REQUIRED || this == CANCELLED;
    }
}
