/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port for reading pending notifications non-destructively and acknowledging displayed ones.
 */
public interface UserNotificationQuery {

    List<UserNotification> pending(String channelId);

    void acknowledge(String channelId, Set<UUID> notificationIds);
}
