/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import java.util.Locale;

/**
 * The severity of a message to the user. It decides the colour, the icon, and the dismissal of the toast (ADR-024):
 * {@link #INFO} and {@link #SUCCESS} close themselves after {@value #AUTO_HIDE_DELAY_MS} ms, {@link #WARNING} and
 * {@link #ERROR} stay until the user closes them. A toast with an action stays whatever its severity (WCAG 2.2.1).
 */
public enum ToastSeverity {
    /** A hint. */
    INFO("bi-info-circle-fill", true),
    /** An action succeeded. */
    SUCCESS("bi-check-circle-fill", true),
    /** A problem that the user should notice. */
    WARNING("bi-exclamation-triangle-fill", false),
    /** A failure. */
    ERROR("bi-x-octagon-fill", false);

    /** The time in milliseconds after which a toast that closes itself disappears. */
    public static final int AUTO_HIDE_DELAY_MS = 6000;

    private final String icon;
    private final boolean closesItself;

    ToastSeverity(final String icon, final boolean closesItself) {
        this.icon = icon;
        this.closesItself = closesItself;
    }

    /**
     * @return the lowercase name, the suffix of the CSS class {@code torg-toast-<key>}.
     */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the Bootstrap Icons class.
     */
    public String icon() {
        return icon;
    }

    /**
     * @param action whether the toast offers an action.
     * @return whether the toast closes itself.
     */
    public boolean autoHide(final boolean action) {
        return closesItself && !action;
    }

    /**
     * @param action whether the toast offers an action.
     * @return the delay in milliseconds before the toast closes itself; {@code 0} for a toast that stays.
     */
    public int delayMs(final boolean action) {
        return autoHide(action) ? AUTO_HIDE_DELAY_MS : 0;
    }
}
