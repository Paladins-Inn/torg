/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind;

import java.util.List;

/**
 * View model for a single row in a generic category summary table (FR-003, FR-006).
 *
 * @param detailPath canonical slug-based detail URL for the entry
 * @param cells      ordered cell values matching the category's {@code ColumnDescriptor}s
 */
public record TableRowViewModel(String detailPath, List<TableCellViewModel> cells) {

    /**
     * The name of the entry of the row, for link texts that name their entry, for example the DriveThruRPG link of a
     * publication (A11Y-28).
     *
     * @return the text of the first primary link cell; empty when the row has none.
     */
    public String primaryText() {
        return cells.stream()
                .filter(cell -> cell.kind() == CellKind.PRIMARY_LINK)
                .map(TableCellViewModel::text)
                .findFirst()
                .orElse("");
    }
}
