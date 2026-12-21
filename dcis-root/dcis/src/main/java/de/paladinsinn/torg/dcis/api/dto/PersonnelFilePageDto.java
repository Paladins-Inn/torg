/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * A page of the personnel file of an operative: missions and reports, newest first.
 *
 * @param content       the entries of the page.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of entries.
 * @param totalPages    the number of pages.
 */
public record PersonnelFilePageDto(
        List<PersonnelFileEntryDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
