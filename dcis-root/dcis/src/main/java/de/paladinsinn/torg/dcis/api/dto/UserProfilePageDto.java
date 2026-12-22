/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * A page of user profiles, ordered by name (ADR-056).
 *
 * @param content       the profiles of this page.
 * @param page          the zero based page number.
 * @param size          the page size.
 * @param totalElements the number of profiles the caller may see.
 * @param totalPages    the number of pages.
 */
public record UserProfilePageDto(
        List<UserProfileSummaryDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
