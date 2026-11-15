/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.util.List;
import java.util.Map;

/**
 * Generic view model for rendering the complete detailed view of any accessible catalog entry
 * across all 17 categories (FR-007, FR-016).
 *
 * @param nav             shared global navigation model
 * @param area            catalog area
 * @param header          entry title, canonical URL, clearance, and cosm badges
 * @param attributeGroups structured statistics and attribute cards
 * @param proseSections   censored and sanitized rich-text prose blocks
 * @param embeddedGroups  titled lists of accessible referenced entries
 * @param publications    source publication attribution links
 */
public record DetailViewModel(
        NavContextViewModel nav,
        CatalogArea area,
        DetailHeader header,
        List<AttributeGroupViewModel> attributeGroups,
        List<RenderedProseSection> proseSections,
        Map<String, List<LinkedEntryViewModel>> embeddedGroups,
        List<PublicationLinkViewModel> publications) {

    /**
     * Header metadata of a detail page.
     *
     * @param name            entry display name
     * @param canonicalPath   canonical slug-based detail URL
     * @param clearanceSymbol Greek clearance symbol (nullable)
     * @param clearanceName   clearance full name (nullable)
     * @param cosms           cosm badges
     */
    public record DetailHeader(
            String name,
            String canonicalPath,
            String clearanceSymbol,
            String clearanceName,
            List<CosmBadgeViewModel> cosms) {
    }
}
