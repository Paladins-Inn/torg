/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.article.ArticleLanguage;

import java.util.List;

/**
 * A file-based article page (ADR-054).
 *
 * @param frame the layout data.
 * @param title the title of the article.
 * @param html  the sanitised HTML of the article text.
 * @param languages the languages of the article for the language selection.
 * @param notice    the note that the article is not available in the requested language, {@code null} if it is.
 * @param language  the language tag of the shown article variant, the {@code lang} of the article.
 */
public record ArticleView(Frame frame, String title, String html, List<ArticleLanguage> languages, String notice,
                          String language) {
}
