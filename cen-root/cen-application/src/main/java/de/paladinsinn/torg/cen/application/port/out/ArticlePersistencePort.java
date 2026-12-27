/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.List;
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
     * @param source the key of a source object.
     * @return the articles of all factions about the source object.
     */
    List<Article> findBySource(SourceRef source);

    /**
     * @param faction the slug of a faction.
     * @return every article of the faction.
     */
    List<Article> findByFaction(String faction);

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
     * Creates or changes an article.
     *
     * @param article the article.
     * @return the stored article with its new version.
     */
    Article save(Article article);

    /**
     * @param id the id of the article to delete.
     */
    void delete(UUID id);
}
