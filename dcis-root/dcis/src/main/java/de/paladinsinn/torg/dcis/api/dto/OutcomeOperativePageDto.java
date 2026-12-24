/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * One page of operatives of the evaluation of a decision point (ADR-062).
 *
 * @param content       the operatives of the page.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of all matching operatives.
 * @param totalPages    the number of pages.
 */
public record OutcomeOperativePageDto(List<OutcomeOperativeDto> content, int page, int size, long totalElements,
                                      int totalPages) {
}
