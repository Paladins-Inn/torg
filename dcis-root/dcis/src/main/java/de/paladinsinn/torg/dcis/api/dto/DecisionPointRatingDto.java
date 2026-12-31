/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The rating of a decision point (ADR-006, ADR-062).
 *
 * @param xp           the XP per faction slug.
 * @param expectedXp   the XP per faction slug of the rating that the caller read; {@code null} or empty for a decision
 *                     point without a rating. Another stored rating is refused.
 * @param expectedLongText the long text that the caller read; the rating publishes it. Another stored text is refused.
 * @param historyEntry the text of the history entry of the decision point; {@code null} or blank for the default.
 */
public record DecisionPointRatingDto(
        @Nullable Map<String, Integer> xp,
        @Nullable Map<String, Integer> expectedXp,
        @Nullable String expectedLongText,
        @Nullable String historyEntry
) {
}
