/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceNotice;

/**
 * What the page of the editor showed about an article (ADR-065). The last save wins, but nobody changes or releases an article
 * whose publication state or notice is another one than the own page showed. So no form writes a name back that an erasure
 * removed, and no draft replaces a published text unseen.
 *
 * @param state  the publication state that the page showed; {@code null} fits no article.
 * @param notice the notice that the page showed, or {@code null}.
 */
public record SeenArticle(ArticleState state, SourceNotice notice) {
    /**
     * @param article an article.
     * @return what a page shows about it.
     */
    public static SeenArticle of(final Article article) {
        return new SeenArticle(article.state(), article.notice());
    }
}
