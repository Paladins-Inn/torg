/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import java.util.List;

/**
 * One page of old system information messages in the REST API (ADR-059).
 *
 * @param content       the messages, the most recently archived first.
 * @param page          the page number, starting at 0.
 * @param size          the page size.
 * @param totalElements the number of old messages.
 * @param totalPages    the number of pages, at least 1.
 */
public record SystemInformationPageDto(List<SystemInformationSummaryDto> content, int page, int size,
                                       long totalElements, int totalPages) {
}
