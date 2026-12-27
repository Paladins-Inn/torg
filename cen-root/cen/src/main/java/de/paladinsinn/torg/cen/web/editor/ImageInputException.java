/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import lombok.Getter;

/**
 * A new image of the editing page is refused (ADR-042).
 */
@Getter
class ImageInputException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The id of the field with the refused input. */
    private final String field;
    /** The key of the text that explains the refusal. */
    private final String key;

    /**
     * @param field the id of the field with the refused input.
     * @param key   the key of the text that explains the refusal.
     * @param cause the cause; may be {@code null}.
     */
    ImageInputException(final String field, final String key, final Throwable cause) {
        super("Image refused: " + key, cause);
        this.field = field;
        this.key = key;
    }
}
