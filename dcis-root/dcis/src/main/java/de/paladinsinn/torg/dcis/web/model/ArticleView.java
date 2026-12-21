/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A file-based article page (ADR-054).
 *
 * @param frame the layout data.
 * @param title the title of the article.
 * @param html  the sanitised HTML of the article text.
 */
public record ArticleView(Frame frame, String title, String html) {
}
