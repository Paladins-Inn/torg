/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Locale;

/**
 * The state of a decision point. It follows from the clock and the rating and is never stored (ADR-062).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public enum DecisionPointState {
    /** Not rated, the target time lies in the future. */
    OPEN,
    /** Not rated, the target time has been reached: the organisers may rate it. */
    DUE,
    /** Rated at least once. */
    RATED;

    /**
     * @return the language neutral slug, for example {@code due}.
     */
    public String getSlug() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param slug the slug, for example {@code rated}.
     * @return the state.
     * @throws IllegalArgumentException if the slug names no state.
     */
    public static DecisionPointState fromSlug(final String slug) {
        return Arrays.stream(values()).filter(state -> state.getSlug().equals(slug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown decision point state. state=" + slug));
    }
}
