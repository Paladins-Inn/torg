/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.web.ArticlePage;
import de.paladinsinn.torg.cen.web.TeaserView;

/**
 * The model of the preview {@code cen/pages/editorPreview.jte} (ADR-065): the article and its teasers in the models and
 * the fragments of the public pages.
 *
 * @param article the detail page.
 * @param teaser  the teaser of the main page.
 */
public record PreviewPage(ArticlePage article, TeaserView teaser) {
}
