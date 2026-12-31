/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

/**
 * One language variant of a news article as an editor sees it (ADR-065, ADR-071).
 *
 * @param language      the language tag.
 * @param title         the title.
 * @param teaser        the teaser in Markdown.
 * @param text          the article text in Markdown.
 * @param titleImageAlt the alternative text of the title image.
 * @param aiAssisted    whether the variant holds the output of an AI service; it stays when the text changes later.
 * @param complete      whether the variant has a title, a teaser, and a text, so readers can see it.
 */
public record EditorVariantMcpDto(String language, String title, String teaser, String text, String titleImageAlt,
                                  boolean aiAssisted, boolean complete) {
}
