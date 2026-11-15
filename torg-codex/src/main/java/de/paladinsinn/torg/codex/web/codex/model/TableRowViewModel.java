/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import java.util.List;

/**
 * View model for a single row in a generic category summary table (FR-003, FR-006).
 *
 * @param detailPath canonical slug-based detail URL for the entry
 * @param cells      ordered cell values matching the category's {@code ColumnDescriptor}s
 */
public record TableRowViewModel(String detailPath, List<TableCellViewModel> cells) {
}
