/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * A manual history entry (ADR-053). The creator is the caller; the roles decide which types the caller may add.
 *
 * @param type the type slug: {@code public}, {@code private}, or {@code secret}.
 * @param data the text of the entry.
 */
public record HistoryEntryWriteDto(String type, String data) {
}
