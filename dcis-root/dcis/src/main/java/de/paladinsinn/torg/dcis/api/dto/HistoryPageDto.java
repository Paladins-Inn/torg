/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * A page of history entries, newest first (ADR-053).
 *
 * @param content       the entries of the page.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of entries the caller may read.
 * @param totalPages    the number of pages.
 */
public record HistoryPageDto(
        List<HistoryEntryDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
