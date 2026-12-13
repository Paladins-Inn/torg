/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruSessionSyncState;
import de.paladinsinn.security.SyncStatus;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionAttributeListener;
import jakarta.servlet.http.HttpSessionBindingEvent;
import lombok.RequiredArgsConstructor;

/**
 * {@link HttpSessionAttributeListener} observing the session's {@link DriveThruSessionSyncState}
 * and pushing every status change live to the session's open reader pages as a
 * {@code sync-status} SSE frame (ADR-023, ADR-024 decision 5).
 *
 * <p>The listener keeps {@code DriveThruLibrarySynchronizer} unaware of SSE and JTE: the
 * synchronizer only stores its state in the session, the web layer turns state changes into
 * sidebar updates. Batch progress updates that keep the status unchanged are not pushed.</p>
 */
@RequiredArgsConstructor
public class LibrarySyncStatusSessionListener implements HttpSessionAttributeListener {

    private final SseNotificationBroadcaster sseBroadcaster;

    @Override
    public void attributeAdded(final HttpSessionBindingEvent event) {
        if (isSyncState(event)) {
            pushIfChanged(event.getSession(), null, event.getValue());
        }
    }

    @Override
    public void attributeReplaced(final HttpSessionBindingEvent event) {
        if (isSyncState(event)) {
            HttpSession session = event.getSession();
            Object current;
            try {
                current = session.getAttribute(event.getName());
            } catch (IllegalStateException invalidated) {
                return;
            }
            pushIfChanged(session, statusOf(event.getValue()), current);
        }
    }

    private void pushIfChanged(final HttpSession session, final SyncStatus previous, final Object currentValue) {
        SyncStatus current = statusOf(currentValue);
        if (current == null || current == previous) {
            return;
        }
        Object channelId;
        try {
            channelId = session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR);
        } catch (IllegalStateException invalidated) {
            return;
        }
        if (channelId instanceof String channel && !channel.isBlank()) {
            sseBroadcaster.pushSyncStatus(channel, SyncIndicator.forLiveChange(current));
        }
    }

    private static boolean isSyncState(final HttpSessionBindingEvent event) {
        return event != null
                && event.getSession() != null
                && DriveThruSessionSyncState.SYNC_STATE_KEY.equals(event.getName());
    }

    private static SyncStatus statusOf(final Object value) {
        return value instanceof DriveThruSessionSyncState state ? state.status() : null;
    }
}
