/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * The model of the detail page template {@code cen/pages/article.jte} (ADR-065).
 *
 * @param frame   the page frame.
 * @param article the released article, with sanitised teaser and text.
 */
public record ArticlePage(CenFrame frame, NewsArticleView article) {
}
