/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.util.Objects;

/**
 * Cluster event: a notification was queued for a session channel (ADR-024, amendment 2026-12-15).
 *
 * <p>Every replica, including the publishing one, adds the notification to its copy of the channel's pending toasts
 * and pushes it to its own SSE streams when it is new there.</p>
 *
 * @param channelId    opaque session notification channel id (not the session id)
 * @param notification queued notification
 */
public record NotificationEnqueued(String channelId, UserNotification notification) implements ClusterEvent {

    public NotificationEnqueued {
        Objects.requireNonNull(channelId, "channelId");
        Objects.requireNonNull(notification, "notification");
    }
}
