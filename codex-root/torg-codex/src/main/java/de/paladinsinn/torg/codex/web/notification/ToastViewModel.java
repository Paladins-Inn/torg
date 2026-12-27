/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.core.content.message.ToastAction;
import de.paladinsinn.torg.core.content.message.ToastSeverity;
import de.paladinsinn.torg.core.content.message.ToastView;

import java.util.Locale;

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

    /**
     * @return the shared toast of {@code torg-content} (ADR-024); an action without a target reloads the page.
     */
    public ToastView view() {
        return ToastView.builder()
                .id(content.id())
                .notificationId(content.notificationId())
                .severity(ToastSeverity.valueOf(presentation.severityKey().toUpperCase(Locale.ROOT)))
                .title(content.title())
                .text(content.message())
                .action(action == null ? null : action.targetPath() == null ? ToastAction.reload(action.label())
                        : new ToastAction(action.label(), action.targetPath(), null))
                .visible(true)
                .build();
    }
}
