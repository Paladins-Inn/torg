/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port: reads what the AI assistance needs (ADR-071), each call in a short read-only transaction of its own, so
 * none is open while the AI service works.
 */
public interface ArticleAssistContextQuery {
    /**
     * @param caller  the editor.
     * @param article the id of the article.
     * @return the article with its source copy and the copies of the operatives of the team and of the source; empty if
     *         the article is missing or outside the scope of the editor.
     */
    Optional<Context> context(EditorCaller caller, UUID article);

    /**
     * @param operatives the keys of operatives.
     * @return their stored copies by key; a missing copy is missing in the map.
     */
    Map<SourceRef, SourceObject> operatives(Collection<SourceRef> operatives);

    /**
     * @param variant a language variant, stored or not.
     * @return the operatives that readers of the variant can follow a link to.
     */
    Set<SourceRef> linkedOperatives(ArticleVariant variant);

    /**
     * @param markdown a Markdown text.
     * @return the addresses of the links that the renderer of the pages reads from it.
     */
    List<String> addresses(String markdown);

    /**
     * What a request of the assistant works with.
     *
     * @param article    the article.
     * @param source     the source copy, or {@code null} if it is gone.
     * @param operatives the copies of the operative of the source and of the members of its team, by key.
     */
    record Context(Article article, SourceObject source, Map<SourceRef, SourceObject> operatives) {
        /** Copies the operatives. */
        public Context {
            operatives = Map.copyOf(operatives);
        }
    }
}
