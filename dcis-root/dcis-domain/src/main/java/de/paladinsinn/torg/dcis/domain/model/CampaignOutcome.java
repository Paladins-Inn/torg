/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Locale;

/**
 * The outcome of a debrief or a report in the evaluation of a decision point: the success levels of both on one scale
 * (ADR-062). A debrief never fails ({@link DebriefSuccess}); a report may ({@link ReportSuccess}).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public enum CampaignOutcome {
    /** The mission failed; only reports record it. */
    FAILED,
    /** A success. */
    SUCCESS,
    /** A good success. */
    GOOD,
    /** An outstanding success. */
    OUTSTANDING;

    /**
     * @param success the success level of a debrief.
     * @return the outcome of the same name.
     */
    public static CampaignOutcome of(final DebriefSuccess success) {
        return valueOf(success.name());
    }

    /**
     * @param success the success level of a report.
     * @return the outcome of the same name.
     */
    public static CampaignOutcome of(final ReportSuccess success) {
        return valueOf(success.name());
    }

    /**
     * @return the language neutral slug, for example {@code outstanding}.
     */
    public String getSlug() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param slug the slug, for example {@code good}.
     * @return the outcome.
     * @throws IllegalArgumentException if the slug names no outcome.
     */
    public static CampaignOutcome fromSlug(final String slug) {
        return Arrays.stream(values()).filter(outcome -> outcome.getSlug().equals(slug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown outcome. outcome=" + slug));
    }
}
