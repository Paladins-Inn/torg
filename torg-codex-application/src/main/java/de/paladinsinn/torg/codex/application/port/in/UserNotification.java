/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable generic user notification queued for delivery to a user session channel (FR-005).
 *
 * @param id        unique notification identifier used for deduplication and acknowledgment
 * @param severity  display and dismissal severity
 * @param title     concise plain-text heading
 * @param message   plain-text body free of secrets or raw upstream payloads
 * @param createdAt creation timestamp
 * @param action    optional interactive action, or {@code null}
 */
public record UserNotification(
        UUID id,
        NotificationSeverity severity,
        String title,
        String message,
        Instant createdAt,
        NotificationAction action) {
}
