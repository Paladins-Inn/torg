/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import java.util.Objects;

/**
 * The optional action of a toast (ADR-024).
 *
 * @param label the localized label.
 * @param href  the target of the link, from the application and never from the request; {@code null} for a button that
 *              reloads the current page.
 * @param icon  the Bootstrap Icons class of the label; {@code null} for none.
 */
public record ToastAction(String label, String href, String icon) {
    /**
     * Validates the action.
     */
    public ToastAction {
        Objects.requireNonNull(label, "label");
    }

    /**
     * @param label the localized label.
     * @return a button that reloads the current page.
     */
    public static ToastAction reload(final String label) {
        return new ToastAction(label, null, "bi-arrow-clockwise");
    }
}
