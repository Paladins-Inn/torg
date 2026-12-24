/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The judgment of an arbitration.
 *
 * @param judgment     the judgment; mandatory.
 * @param version      the version that the caller read; {@code null} skips the check of concurrent changes.
 * @param historyEntry the text of the history entry; absent or blank for the default text (ADR-053).
 */
public record ArbitrationConcludeDto(String judgment, Integer version, String historyEntry) {
}
