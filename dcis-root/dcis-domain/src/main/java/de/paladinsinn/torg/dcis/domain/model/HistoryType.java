/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Locale;

/**
 * The type of a history entry decides who may read it (ADR-053).
 */
public enum HistoryType {
    /** Everyone who may see the data object. */
    PUBLIC,
    /** {@code ADMIN}, {@code JUDGE}, {@code ORGA}, the creator of the entry, and the user controlling the object. */
    PRIVATE,
    /** {@code ADMIN}, {@code JUDGE}, and {@code ORGA} only. */
    SECRET;

    /**
     * @return the language neutral slug, for example {@code public}.
     */
    public String getSlug() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param slug the slug, for example {@code private}.
     * @return the type.
     * @throws IllegalArgumentException if the slug names no type.
     */
    public static HistoryType fromSlug(final String slug) {
        return Arrays.stream(values()).filter(type -> type.getSlug().equals(slug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown history type. type=" + slug));
    }
}
