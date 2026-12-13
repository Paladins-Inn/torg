/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind;

import java.util.List;

/**
 * View model for a single cell inside a generic catalog table row (FR-003, FR-016).
 *
 * @param kind       cell presentation kind
 * @param text       display text (symbol for clearance, label for primary link)
 * @param href       link target (detail URL for {@code PRIMARY_LINK}, external URL for {@code EXTERNAL_LINK})
 * @param cosmBadges styled cosm badges when {@code kind == COSM_BADGES}
 * @param markupValue censored HTML when {@code kind == MARKUP}
 */
public record TableCellViewModel(
        CellKind kind,
        String text,
        String href,
        List<CosmBadgeViewModel> cosmBadges,
        SanitizedHtml markupValue) {
}
