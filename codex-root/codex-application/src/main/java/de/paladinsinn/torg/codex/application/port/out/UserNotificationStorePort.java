/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.application.port.in.UserNotification;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port storing pending notifications per opaque session channel and tracking currently
 * authenticated user channels for administrative broadcasts (ADR-024).
 */
public interface UserNotificationStorePort {

    void enqueue(String channelId, UserNotification notification);

    List<UserNotification> pending(String channelId, int limit);

    void acknowledge(String channelId, Set<UUID> notificationIds);

    void registerAuthenticatedChannel(String channelId);

    Set<String> authenticatedChannels();

    void clear(String channelId);
}
