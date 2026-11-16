/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.UserNotification;

/**
 * In-process Spring application event emitted whenever a {@link UserNotification} is stored for a
 * live session channel, driving immediate {@code SseEmitter} push delivery (ADR-024).
 *
 * @param channelId    opaque session notification channel identifier
 * @param notification stored notification instance
 */
public record UserNotificationPublished(
        String channelId,
        UserNotification notification) {
}
