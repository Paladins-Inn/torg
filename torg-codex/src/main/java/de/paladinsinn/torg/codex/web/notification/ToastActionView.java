/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

/**
 * View model for an optional interactive button or link inside a toast notification.
 *
 * @param label      button/link label
 * @param kind       {@code reload} or {@code navigate}
 * @param targetPath validated internal path for {@code navigate}, or {@code null}
 */
public record ToastActionView(
        String label,
        String kind,
        String targetPath) {
}
