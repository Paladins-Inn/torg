/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.LibrarySyncRun;
import de.paladinsinn.security.LibrarySyncRunChanged;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;

/**
 * Pushes every status change of a library sync run live to the open reader pages of the run's session as a
 * {@code sync-status} SSE frame (ADR-023, ADR-024 decision 5).
 *
 * <p>The changes come from this replica's {@code LibrarySyncRegistry}, which every replica feeds from the cluster
 * events, so each replica pushes to its own SSE streams. The worker stays unaware of SSE and JTE. Progress that keeps
 * the status unchanged is not pushed.</p>
 *
 * <p>Not final: Spring Modulith observability wraps event listeners in CGLIB proxies.</p>
 */
@RequiredArgsConstructor
public class LibrarySyncStatusListener {

    @NonNull
    private final SseNotificationBroadcaster sseBroadcaster;

    /**
     * Pushes the run's new indicator when its status changed and the run belongs to a session channel.
     *
     * @param change change of this replica's copy of a run
     */
    @EventListener
    public void onRunChanged(final LibrarySyncRunChanged change) {
        if (change == null || !change.statusChanged()) {
            return;
        }
        LibrarySyncRun run = change.run();
        String channelId = run.channelId();
        if (channelId == null || channelId.isBlank()) {
            return;
        }
        sseBroadcaster.pushSyncStatus(channelId, SyncIndicator.forLiveChange(run.status()));
    }
}
