/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.util.List;

/**
 * Closed purchase-teaser view model for unowned single entries (FR-011, ADR-019).
 *
 * <p>Carries exclusively the entry's name, its category, and the unlocking publications—never
 * protected statistics, clearance, cosms, or prose.
 *
 * @param nav              shared global navigation model
 * @param area             entry catalog area
 * @param entryName        entry display name
 * @param requiredProducts sorted required products that unlock this entry
 */
public record TeaserViewModel(
        NavContextViewModel nav,
        CatalogArea area,
        String entryName,
        List<HomeViewModel.PublicationCard> requiredProducts) {
}
