/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.Set;

/**
 * View model for a styled Torg Eternity Cosm badge.
 *
 * @param slug     normalized cosm slug
 * @param label    display name
 * @param cssClass Bootstrap / codex theme CSS class
 */
public record CosmBadgeViewModel(String slug, String label, String cssClass) {

    private static final Set<String> KNOWN_THEMED_COSMS = Set.of(
            "aysle", "core-earth", "cyberpapacy", "living-land", "nile-empire",
            "orrorsh", "pan-pacifica", "tharkold", "universal", "unknown");

    public static CosmBadgeViewModel of(final String rawSlug, final String explicitLabel) {
        String normalized = CatalogSlugs.normalize(rawSlug);
        String label = explicitLabel != null && !explicitLabel.isBlank()
                ? explicitLabel
                : EntityType.toDisplayName(normalized);
        String themeSuffix = KNOWN_THEMED_COSMS.contains(normalized) ? normalized : "unknown";
        return new CosmBadgeViewModel(normalized, label, "badge badge-cosm badge-cosm-" + themeSuffix);
    }
}
