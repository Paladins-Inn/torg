/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * View model of a file-based article page {@code /articles/<slug>} (ADR-045).
 *
 * @param nav     shared navigation context
 * @param title   the article title from the file's front matter
 * @param content the censored and sanitized article body
 */
public record ArticleViewModel(NavContextViewModel nav, String title, SanitizedHtml content) {
}
