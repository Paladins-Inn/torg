/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.SyncStatus;

/**
 * Reader sidebar indicator for the session's asynchronous DriveThruRPG library synchronization
 * (ADR-023, ADR-024 decision 5).
 *
 * <p>A page rendered after a sync has completed already shows the new library, so
 * {@link SyncStatus#COMPLETED} only maps to {@link #UPDATED} ("reload to see it") when the change
 * is pushed live to a page that was rendered before the completion.</p>
 */
public enum SyncIndicator {
    /** Nothing to show. */
    NONE,
    /** The library is being loaded in the background. */
    RUNNING,
    /** A sync completed after the page was rendered; reloading shows the new library. */
    UPDATED,
    /** The sync failed; "Reload Library" retries it. */
    FAILED,
    /** The DriveThruRPG session expired; the user has to sign in again. */
    REAUTH_REQUIRED,
    /** The sync went silent and is being restarted (ADR-023, amendment 2026-12-15). */
    INTERRUPTED,
    /** The reader cancelled the sync; the worker has not confirmed yet. */
    CANCELLING;

    /**
     * Maps the session's sync status to the indicator of a freshly rendered page.
     *
     * @param status current sync status, or {@code null} when no sync state exists
     * @return indicator for server-side rendering
     */
    public static SyncIndicator forPage(final SyncStatus status) {
        if (status == null) {
            return NONE;
        }
        return switch (status) {
            case RUNNING -> RUNNING;
            case FAILED -> FAILED;
            case REAUTH_REQUIRED -> REAUTH_REQUIRED;
            case INTERRUPTED -> INTERRUPTED;
            case CANCEL_REQUESTED -> CANCELLING;
            case IDLE, COMPLETED, CANCELLED -> NONE;
        };
    }

    /**
     * Maps a live sync status change to the indicator pushed to already open pages.
     *
     * @param status new sync status, or {@code null}
     * @return indicator for the live {@code sync-status} SSE frame
     */
    public static SyncIndicator forLiveChange(final SyncStatus status) {
        return status == SyncStatus.COMPLETED ? UPDATED : forPage(status);
    }
}
