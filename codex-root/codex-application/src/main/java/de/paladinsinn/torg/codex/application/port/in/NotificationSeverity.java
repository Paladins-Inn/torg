/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import lombok.RequiredArgsConstructor;

/**
 * Domain-agnostic severity tier for user notifications across reader and administrative surfaces (FR-005).
 */
@RequiredArgsConstructor
public enum NotificationSeverity {
    INFO(true),
    SUCCESS(true),
    WARNING(false),
    ERROR(false);

    private final boolean autoDismiss;

    /**
     * Indicates whether UI surfaces should automatically dismiss this notification after a brief delay.
     *
     * @return {@code true} for {@link #INFO} and {@link #SUCCESS}; {@code false} for sticky severities
     */
    public boolean autoDismiss() {
        return autoDismiss;
    }
}
