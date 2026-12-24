/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.Map;

/**
 * The rating of a decision point (ADR-006, ADR-062).
 *
 * @param version      the version of the decision point the caller read; {@code null} skips the check.
 * @param xp           the XP per faction slug.
 * @param historyEntry the text of the history entry of the decision point; {@code null} or blank for the default.
 */
public record DecisionPointRatingDto(Integer version, Map<String, Integer> xp, String historyEntry) {
}
