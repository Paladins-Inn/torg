/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port of the articles (ADR-065).
 */
public interface ArticlePersistencePort {
    /**
     * @param id the id of the article.
     * @return the article.
     */
    Optional<Article> findById(UUID id);

    /**
     * @param ids the ids of articles.
     * @return the articles that exist, in any order.
     */
    List<Article> findAll(Collection<UUID> ids);

    /**
     * @param source the key of a source object.
     * @return the articles of all factions about the source object.
     */
    List<Article> findBySource(SourceRef source);

    /**
     * @param operative the key of an operative.
     * @return the articles of all factions with a language variant that links to the page of the operative in the DCIS
     *         ({@link Article#linkedOperatives()}).
     */
    List<Article> findLinkingTo(SourceRef operative);

    /**
     * @return the ids of the articles that were stored before their links to operatives were.
     */
    List<UUID> findWithUnreadLinks();

    /**
     * Reads an article whose links are not read yet and holds it until the end of the transaction. A parallel call waits
     * and then finds nothing.
     *
     * @param id the id of the article.
     * @return the article; empty if its links are read or it is gone.
     */
    Optional<Article> lockWithUnreadLinks(UUID id);

    /**
     * Finds a page of the work list, sorted by the state in the order of {@link ArticleState}, then the latest change
     * first, then by the id.
     *
     * @param filter the filter.
     * @param page   the page, starting at 1.
     * @param size   the number of articles of a page.
     * @return the articles of the page.
     */
    List<Article> findPage(ArticleFilter filter, int page, int size);

    /**
     * @param filter the filter.
     * @return the number of articles that pass the filter, by state; a state without articles is missing.
     */
    Map<ArticleState, Long> countByState(ArticleFilter filter);

    /**
     * @param faction the slug of a faction.
     * @param state   the state.
     * @return the articles of the faction in the state.
     */
    List<Article> findByFactionAndState(String faction, ArticleState state);

    /**
     * @return the drafts that no editor changed, of every faction.
     */
    List<Article> findUneditedDrafts();

    /**
     * Creates or changes an article. A change is refused with an exception for a failed optimistic lock if the stored
     * article has another version than the given one, whatever transaction the caller read it in.
     *
     * <p>If the article names a pseudonymised operative before or after the change, the save also erases all former states of
     * the article from the change log, with the rows that this change adds (ADR-066). So no caller can bring a removed name
     * back into the change log.</p>
     *
     * @param article the article with the version that the caller read.
     * @return the stored article with its new version.
     */
    Article save(Article article);

    /**
     * Deletes an article unless it changed since the caller read it.
     *
     * @param id      the id of the article to delete.
     * @param version the version that the caller read.
     * @return whether the article was deleted; {@code false} if it has another version or is gone.
     */
    boolean delete(UUID id, int version);

    /**
     * Erases all former states of every article, deleted ones included, that was ever about an operative or linked to it.
     * Called after the changes of the transaction.
     *
     * @param operative the pseudonymised operative.
     */
    void forgetNaming(SourceRef operative);
}
