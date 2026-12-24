/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * A page of arbitrations.
 *
 * @param content       the arbitrations of this page.
 * @param page          the zero based page number.
 * @param size          the page size.
 * @param totalElements the number of arbitrations found.
 * @param totalPages    the number of pages.
 */
public record ArbitrationPageDto(
        List<ArbitrationSummaryDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
