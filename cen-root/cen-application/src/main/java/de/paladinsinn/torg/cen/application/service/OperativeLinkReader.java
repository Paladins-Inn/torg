/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.OperativeLinks;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Reads the operatives that an article links to from what its readers get (ADR-065). The stored result decides the
 * release, the notices, and the retention alike.
 */
final class OperativeLinkReader {
    private final ArticleLinks links;

    /**
     * @param links the links of the rendered variants.
     */
    OperativeLinkReader(final ArticleLinks links) {
        this.links = Objects.requireNonNull(links, "links");
    }

    /**
     * @param article an article whose variants may have changed.
     * @return the article with the operatives that its variants link to.
     */
    Article read(final Article article) {
        return article.withLinkedOperatives(operatives(article.sortedVariants()));
    }

    /**
     * @param variants language variants.
     * @return the operatives that they link to.
     */
    Set<SourceRef> operatives(final Collection<ArticleVariant> variants) {
        return OperativeLinks.in(variants.stream().map(links::addresses).flatMap(List::stream).toList());
    }
}
