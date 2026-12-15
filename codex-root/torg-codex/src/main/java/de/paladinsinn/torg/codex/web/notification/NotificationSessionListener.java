/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import lombok.RequiredArgsConstructor;

/**
 * {@link HttpSessionListener} closing active SSE streams and purging pending session notifications
 * when an HTTP session is invalidated or expires (FR-011, ADR-024).
 *
 * <p>Only servlet container sessions report their destruction. Spring Session does not, so there the
 * notification store's time to live ends idle channels ({@code torg.codex.notifications.ttl}, ADR-024,
 * amendment 2026-12-15); sign-out still calls {@link #cleanupSession(HttpSession)} at once.</p>
 */
@RequiredArgsConstructor
public class NotificationSessionListener implements HttpSessionListener {

    private final UserNotificationStorePort storePort;
    private final SseNotificationBroadcaster sseBroadcaster;

    @Override
    public void sessionDestroyed(final HttpSessionEvent event) {
        if (event == null || event.getSession() == null) {
            return;
        }
        cleanupSession(event.getSession());
    }

    /**
     * Closes SSE emitters and clears notification storage for the given HTTP session.
     *
     * @param session HTTP session being signed out or destroyed
     */
    public void cleanupSession(final HttpSession session) {
        if (session == null) {
            return;
        }
        try {
            Object rawChannel = session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR);
            if (rawChannel instanceof String channelId && !channelId.isBlank()) {
                sseBroadcaster.closeChannel(channelId);
                storePort.clear(channelId);
            }
        } catch (IllegalStateException ignored) {
            // Session already invalidated.
        }
    }
}
