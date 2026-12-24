/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Arrays;
import java.util.Locale;

/**
 * The source of a row of the evaluation of a decision point: the debrief of a mission or a report (ADR-062).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public enum OutcomeSource {
    /** The debrief of a briefing of an assigned mission. */
    MISSION,
    /** An assigned report. */
    REPORT;

    /**
     * @return the language neutral slug, for example {@code mission}.
     */
    public String getSlug() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param slug the slug, for example {@code report}.
     * @return the source.
     * @throws IllegalArgumentException if the slug names no source.
     */
    public static OutcomeSource fromSlug(final String slug) {
        return Arrays.stream(values()).filter(source -> source.getSlug().equals(slug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown outcome source. source=" + slug));
    }
}
