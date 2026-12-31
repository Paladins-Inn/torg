/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

/**
 * A file-based article of Core Earth News in a list (ADR-054), for example the article {@code about}.
 *
 * @param slug     the slug of the article.
 * @param title    the title.
 * @param language the language tag of the shown variant.
 */
public record InfoArticleMcpSummaryDto(String slug, String title, String language) {
}
