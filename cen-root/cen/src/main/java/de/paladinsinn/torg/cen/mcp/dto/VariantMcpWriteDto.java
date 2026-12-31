/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

import org.jspecify.annotations.Nullable;

/**
 * The texts of one language variant of a news article that an editor saves (ADR-065). Missing texts are saved empty;
 * the use case checks the language and the lengths.
 *
 * @param language      the language: {@code en}, {@code de}, {@code fr}, or {@code es}.
 * @param title         the title.
 * @param teaser        the teaser in Markdown.
 * @param text          the article text in Markdown.
 * @param titleImageAlt the alternative text of the title image.
 */
public record VariantMcpWriteDto(@Nullable String language, @Nullable String title, @Nullable String teaser,
                                 @Nullable String text, @Nullable String titleImageAlt) {
}
