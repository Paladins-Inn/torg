/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

/**
 * Textual identity and message content of a rendered toast notification.
 *
 * @param id             DOM element ID ({@code toast-{uuid}})
 * @param notificationId raw UUID string used for deduplication and acknowledgments
 * @param title          plain-text heading
 * @param message        plain-text body
 */
public record ToastContent(
        String id,
        String notificationId,
        String title,
        String message) {
}
