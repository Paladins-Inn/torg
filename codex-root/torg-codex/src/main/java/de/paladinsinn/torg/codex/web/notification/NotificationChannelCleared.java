/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.util.Objects;

/**
 * Cluster event: the reader signed out, so the session channel ends (ADR-024, amendment 2026-12-15).
 *
 * <p>Every replica drops the channel's pending notifications and its authenticated registration and blocks late
 * notifications for it.</p>
 *
 * @param channelId opaque session notification channel id (not the session id)
 */
public record NotificationChannelCleared(String channelId) implements ClusterEvent {

    public NotificationChannelCleared {
        Objects.requireNonNull(channelId, "channelId");
    }
}
