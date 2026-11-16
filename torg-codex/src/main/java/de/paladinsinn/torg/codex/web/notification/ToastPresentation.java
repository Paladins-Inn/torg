/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

/**
 * Visual, ARIA, and Bootstrap dismissal presentation attributes for a toast notification.
 *
 * @param severityKey lowercase severity key ({@code info}, {@code success}, {@code warning}, {@code error})
 * @param iconCss     Bootstrap Icons class name
 * @param ariaRole    ARIA role ({@code status} or {@code alert})
 * @param ariaLive    ARIA live politeness ({@code polite} or {@code assertive})
 * @param autoHide    whether Bootstrap auto-dismisses the toast
 * @param delayMs     auto-hide delay in milliseconds ({@code 6000} or {@code 0})
 */
public record ToastPresentation(
        String severityKey,
        String iconCss,
        String ariaRole,
        String ariaLive,
        boolean autoHide,
        int delayMs) {
}
