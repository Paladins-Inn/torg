/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.core.content.article.ArticleLanguage;

import java.util.List;

/**
 * View model of a file-based article page {@code /articles/<slug>} (ADR-045).
 *
 * @param nav     shared navigation context
 * @param title   the article title from the file's front matter
 * @param content the censored and sanitized article body
 * @param languages the languages of the article for the language selection
 * @param notice    the note that the article is not available in the requested language, {@code null} if it is
 */
public record ArticleViewModel(NavContextViewModel nav, String title, SanitizedHtml content,
                               List<ArticleLanguage> languages, String notice) {
}
