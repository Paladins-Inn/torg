/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * One page of decision points (ADR-006).
 *
 * @param content       the decision points of the page.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of all matching decision points.
 * @param totalPages    the number of pages.
 */
public record DecisionPointPageDto(List<DecisionPointSummaryDto> content, int page, int size, long totalElements,
                                   int totalPages) {
}
