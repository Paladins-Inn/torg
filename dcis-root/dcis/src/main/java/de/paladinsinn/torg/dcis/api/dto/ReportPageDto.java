/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * One page of reports.
 *
 * @param content       the reports of the page.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of all reports.
 * @param totalPages    the number of pages.
 */
public record ReportPageDto(List<ReportSummaryDto> content, int page, int size, long totalElements, int totalPages) {
}
