/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Publication;

import java.util.List;

/**
 * Landing-page overview summary containing accessible category counts and publication unlock
 * progress (FR-015).
 *
 * @param categories           all 18 categories with accessible entry counts
 * @param ownedPublications    publications currently owned by the caller (including free tier)
 * @param missingPublications  known publications not currently owned by the caller
 * @param unlockedPercentage   percentage (0..100) of known publications owned
 */
public record CodexHomeOverview(
        List<CategorySummary> categories,
        List<Publication> ownedPublications,
        List<Publication> missingPublications,
        double unlockedPercentage) {

    /**
     * Accessible entry count for a single {@link CatalogArea}.
     *
     * @param area            catalog area
     * @param accessibleCount number of entries visible to the current caller
     */
    public record CategorySummary(CatalogArea area, int accessibleCount) {
    }
}
