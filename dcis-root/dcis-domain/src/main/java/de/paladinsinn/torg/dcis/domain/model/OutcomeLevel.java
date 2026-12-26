/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Locale;

/**
 * The success level of a mission or of one operative in it: the one scale of debriefs, reports, and the evaluation of
 * decision points (ADR-062). Every success level includes the failure.
 *
 * @author klenkes74
 * @since 4.0.1
 */
public enum OutcomeLevel {
    /** The mission failed. */
    FAILED,
    /** A success. */
    SUCCESS,
    /** A good success. */
    GOOD,
    /** An outstanding success. */
    OUTSTANDING;

    /**
     * @return the language neutral slug, for example {@code outstanding}.
     */
    public String getSlug() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param slug the slug, for example {@code good}.
     * @return the success level.
     * @throws IllegalArgumentException if the slug names no success level.
     */
    public static OutcomeLevel fromSlug(final String slug) {
        return Arrays.stream(values()).filter(level -> level.getSlug().equals(slug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown outcome. outcome=" + slug));
    }
}
