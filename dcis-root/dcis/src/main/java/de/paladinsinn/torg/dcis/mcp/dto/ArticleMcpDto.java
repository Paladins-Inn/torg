/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

/**
 * An article of the DCIS with its Markdown text (ADR-054).
 *
 * @param slug     the slug.
 * @param title    the title.
 * @param language the language tag.
 * @param text     the Markdown text.
 */
public record ArticleMcpDto(String slug, String title, String language, String text) {
}
