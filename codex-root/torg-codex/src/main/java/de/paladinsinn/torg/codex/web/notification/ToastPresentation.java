/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

/**
 * Visual and Bootstrap dismissal presentation attributes for a toast notification. A toast has no ARIA live role of
 * its own: {@code notifications.js} announces its title and text once through the one live region of the layout
 * (ADR-024, A11Y-15).
 *
 * @param severityKey lowercase severity key ({@code info}, {@code success}, {@code warning}, {@code error})
 * @param iconCss     Bootstrap Icons class name
 * @param autoHide    whether Bootstrap auto-dismisses the toast; never for a toast with an action
 * @param delayMs     auto-hide delay in milliseconds ({@code 6000} or {@code 0})
 */
public record ToastPresentation(
        String severityKey,
        String iconCss,
        boolean autoHide,
        int delayMs) {
}
