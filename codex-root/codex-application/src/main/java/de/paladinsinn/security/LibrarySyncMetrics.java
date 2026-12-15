/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

/**
 * Meters of the distributed library sync (observability concept, ADR-023 amendment 2026-12-15). The Micrometer
 * implementation lives in the application module; {@link #NONE} records nothing.
 */
public interface LibrarySyncMetrics {

    /** Reason of a run that loaded the whole library. */
    String SUCCESS = "success";
    /** Reason of a run that finished without the library pages DriveThruRPG did not deliver. */
    String INCOMPLETE = "incomplete";
    /** Reason of a run that failed. */
    String FAILED = "failed";
    /** Reason of a run whose DriveThruRPG token could not be renewed. */
    String REAUTH_REQUIRED = "reauth-required";
    /** Reason of a run the full executor refused. */
    String REJECTED = "rejected";
    /** Reason of a run the reader cancelled. */
    String CANCELLED = "cancelled";
    /** Reason of a run without heartbeat within the stale timeout. */
    String STALE = "stale";

    /** Records nothing. */
    LibrarySyncMetrics NONE = new LibrarySyncMetrics() {
        @Override
        public void workerStarted() {
            // no meters
        }

        @Override
        public void workerStopped() {
            // no meters
        }

        @Override
        public void ended(final String reason) {
            // no meters
        }

        @Override
        public void restarted() {
            // no meters
        }
    };

    /** A worker started on this replica ({@code torg.codex.library.sync.active} + 1). */
    void workerStarted();

    /** A worker on this replica stopped ({@code torg.codex.library.sync.active} - 1). */
    void workerStopped();

    /**
     * A run ended ({@code torg.codex.library.sync.ended}).
     *
     * @param reason one of the reason constants of this interface
     */
    void ended(String reason);

    /** A stale run was restarted ({@code torg.codex.library.sync.restarted}). */
    void restarted();
}
