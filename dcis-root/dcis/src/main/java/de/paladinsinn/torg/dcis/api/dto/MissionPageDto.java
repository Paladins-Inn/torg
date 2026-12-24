/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * A page of missions.
 *
 * @param content       the missions of this page.
 * @param page          the zero based page number.
 * @param size          the page size.
 * @param totalElements the number of missions found.
 * @param totalPages    the number of pages.
 */
public record MissionPageDto(
        List<MissionSummaryDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
