/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import java.util.List;

/**
 * A page of user profiles in the REST API (ADR-064).
 *
 * @param content       the profiles of the page.
 * @param page          the zero based page.
 * @param size          the page size.
 * @param totalElements the number of matching profiles.
 * @param totalPages    the number of pages, at least one.
 */
public record UserProfilePageDto(List<UserProfileSummaryDto> content, int page, int size, long totalElements,
                                 int totalPages) {
}
