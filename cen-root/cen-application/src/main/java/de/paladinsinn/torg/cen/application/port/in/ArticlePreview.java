/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

/**
 * The unsaved content of an editing page in the views of the readers (ADR-065), so the preview runs through the same
 * templates and the same Markdown pipeline as the public pages.
 *
 * @param teaser the teaser of the main page.
 * @param detail the detail page.
 */
public record ArticlePreview(ArticleTeaser teaser, ArticleDetailView detail) {
}
