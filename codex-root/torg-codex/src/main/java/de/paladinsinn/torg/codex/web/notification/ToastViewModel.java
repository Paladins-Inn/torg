/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

/**
 * Composed presentation view model for a single Bootstrap 5 toast component (ADR-020, ADR-024).
 *
 * @param content      identity and text fields
 * @param presentation severity, icon, ARIA, and dismissal settings
 * @param action       optional interactive action, or {@code null}
 */
public record ToastViewModel(
        ToastContent content,
        ToastPresentation presentation,
        ToastActionView action) {
}
