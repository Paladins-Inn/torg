/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A report of the list: its tile and whether the reader may restore it from the list.
 *
 * @param tile       the tile without image.
 * @param canRestore whether the report is deleted and the reader is its commander or a manager.
 */
public record ReportEntry(ActivityView tile, boolean canRestore) {
}
