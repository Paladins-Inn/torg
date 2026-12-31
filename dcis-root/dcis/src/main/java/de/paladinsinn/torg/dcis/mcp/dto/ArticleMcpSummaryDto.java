/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

/**
 * An article of the DCIS in a list (ADR-054).
 *
 * @param slug     the slug.
 * @param title    the title.
 * @param language the language tag.
 */
public record ArticleMcpSummaryDto(String slug, String title, String language) {
}
