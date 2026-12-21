/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One row of the history fragment.
 *
 * @param date    the localized creation time.
 * @param type    the translated type.
 * @param creator the creator, or a dash if the reader may not see it (ADR-053).
 * @param data    the text of the entry.
 * @param deleted whether the entry is deleted (only listed on request of ADMIN, JUDGE, and ORGA).
 */
public record HistoryRow(String date, String type, String creator, String data, boolean deleted) {
}
