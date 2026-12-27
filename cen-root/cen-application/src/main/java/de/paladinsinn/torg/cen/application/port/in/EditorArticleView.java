/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceObject;

/**
 * An article with its source object for the editor (ADR-065). The source object holds only publishable fields; it is
 * visible to editors only.
 *
 * @param article the article.
 * @param source  the source copy, or {@code null} if it is gone.
 * @param dcisUrl the URL of the source object in the DCIS.
 */
public record EditorArticleView(Article article, SourceObject source, String dcisUrl) {
}
