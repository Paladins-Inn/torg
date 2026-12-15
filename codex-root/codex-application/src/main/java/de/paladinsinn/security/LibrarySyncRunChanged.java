/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import java.util.Objects;

/**
 * Local (not replicated) signal that this replica's copy of a library sync run changed (ADR-023, amendment
 * 2026-12-15). Every replica raises it for the same cluster event, so consumers act per replica: the live sync
 * indicator pushes to the replica's own SSE streams.
 *
 * @param run            run after the change
 * @param previousStatus status before the change, or {@code null} when the run was new to this replica
 * @param cause          cluster event that caused the change
 */
public record LibrarySyncRunChanged(LibrarySyncRun run, SyncStatus previousStatus, Object cause) {

    public LibrarySyncRunChanged {
        Objects.requireNonNull(run, "run");
        Objects.requireNonNull(cause, "cause");
    }

    /**
     * Tells whether the status changed.
     *
     * @return {@code true} when the run is new or its status differs from the previous one
     */
    public boolean statusChanged() {
        return previousStatus != run.status();
    }
}
