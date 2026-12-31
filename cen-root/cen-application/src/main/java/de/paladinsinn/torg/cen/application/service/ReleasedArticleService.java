/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ReleasedArticleQuery;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Lists the released articles of the factions of the catalogue for the sitemap (ADR-069). A draft, an article in
 * work, and a withdrawn article never appear, and neither does an article of a faction outside the catalogue.
 */
@Slf4j
public class ReleasedArticleService implements ReleasedArticleQuery {
    private final ArticlePersistencePort articles;
    private final FactionCatalogue factions;

    /**
     * @param articles the articles.
     * @param factions the faction catalogue.
     */
    public ReleasedArticleService(final ArticlePersistencePort articles, final FactionCatalogue factions) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.factions = Objects.requireNonNull(factions, "factions");
    }

    @Override
    public List<ReleasedArticle> released() {
        Map<UUID, ReleasedArticle> byId = new LinkedHashMap<>();
        for (String faction : factions.slugs()) {
            for (Article article : articles.findByFactionAndState(faction, ArticleState.RELEASED)) {
                if (article.state() == ArticleState.RELEASED && faction.equals(article.faction())) {
                    byId.putIfAbsent(article.id(), new ReleasedArticle(article.id(),
                            article.modified() == null ? article.released() : article.modified()));
                }
            }
        }
        log.debug("Listed the released articles. articles={}", byId.size());
        return List.copyOf(byId.values());
    }
}
