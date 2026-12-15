/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Cluster event: the reader acknowledged notifications of a session channel (ADR-024, amendment 2026-12-15).
 *
 * <p>Every replica drops the notifications from its copy of the channel and remembers their ids, so a late or
 * repeated {@link NotificationEnqueued} for them does not show them again.</p>
 *
 * @param channelId       opaque session notification channel id (not the session id)
 * @param notificationIds acknowledged notification ids
 */
public record NotificationsAcknowledged(String channelId, Set<UUID> notificationIds) implements ClusterEvent {

    public NotificationsAcknowledged {
        Objects.requireNonNull(channelId, "channelId");
        notificationIds = Set.copyOf(Objects.requireNonNull(notificationIds, "notificationIds"));
    }
}
