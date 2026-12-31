/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

/**
 * A file-based article of Core Earth News with its Markdown text (ADR-054).
 *
 * @param slug     the slug of the article.
 * @param title    the title.
 * @param language the language tag of the shown variant.
 * @param text     the Markdown text.
 */
public record InfoArticleMcpDto(String slug, String title, String language, String text) {
}
