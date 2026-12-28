/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * A page of evidences of consents (ADR-041).
 *
 * @param content       the evidences of the page, the latest consent first.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of evidences.
 * @param totalPages    the number of pages.
 */
public record NewsConsentEvidencePageDto(
        List<NewsConsentEvidenceDto> content, int page, int size, long totalElements, int totalPages) {
}
