/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.util.Objects;

/**
 * Cluster event: a session channel belongs to a signed-in reader and receives broadcasts to all authenticated users
 * (ADR-024, amendment 2026-12-15). Every replica registers the channel, or refreshes its registration.
 *
 * @param channelId opaque session notification channel id (not the session id)
 */
public record NotificationChannelRegistered(String channelId) implements ClusterEvent {

    public NotificationChannelRegistered {
        Objects.requireNonNull(channelId, "channelId");
    }
}
