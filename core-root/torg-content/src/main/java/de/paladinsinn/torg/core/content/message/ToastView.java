/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import lombok.Builder;

import java.util.Objects;

/**
 * One toast of the shared fragment {@code torg/messages/toast.jte} (ADR-024). The fragment escapes every text.
 *
 * @param id             the id of the element; {@code null} for none.
 * @param notificationId the id of the message, which keeps it from being listed twice; {@code null} for a message that
 *                       only this page shows.
 * @param code           the fixed code of the message, for the scripts and the tests of the application; {@code null}
 *                       for none.
 * @param severity       the severity.
 * @param title          the localized title.
 * @param text           the localized text.
 * @param action         the optional action; {@code null} for none.
 * @param visible        whether the toast shows without JavaScript as well: the toast of a loaded page, not the content
 *                       of a template or of an answer that a script inserts.
 * @param before         the number of toasts that close themselves and that the user reads first; {@code 0} for none.
 */
@Builder
public record ToastView(String id, String notificationId, String code, ToastSeverity severity, String title,
                        String text, ToastAction action, boolean visible, int before) {
    /**
     * Validates the toast.
     */
    public ToastView {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(text, "text");
    }

    /**
     * @return whether the toast closes itself.
     */
    public boolean autoHide() {
        return severity.autoHide(action != null);
    }

    /**
     * @return the delay in milliseconds before the toast closes itself, with the time of the toasts before it; {@code 0}
     *         for a toast that stays.
     */
    public int delayMs() {
        return severity.delayMs(action != null) * (before + 1);
    }
}
