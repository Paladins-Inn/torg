/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleDeletion;
import de.paladinsinn.torg.cen.application.port.in.ArticleDeletionCommand;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.out.ArticleDeletionEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleKey;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Deletes whole articles (ADR-065). One deletion publishes one {@link ArticlesDeleted}, whatever the number of its articles;
 * a deletion that skips every article publishes none. Each deleted article that was released at least once is also
 * announced to other systems ({@link ArticleDeletionEventPort#deleted(ArticleKey)}); a deleted draft is not.
 */
@Slf4j
public class ArticleDeletionService implements ArticleDeletionCommand {
    private final ArticlePersistencePort articles;
    private final ArticleDeletionEventPort events;

    /**
     * @param articles the articles.
     * @param events   the events of the deletions.
     */
    public ArticleDeletionService(final ArticlePersistencePort articles, final ArticleDeletionEventPort events) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    public ArticleDeletion delete(final EditorCaller caller, final Map<UUID, SeenArticle> seen) {
        Map<UUID, Article> editable = articles.findAll(seen.keySet()).stream()
                .filter(article -> caller.mayEdit(article.faction()))
                .collect(Collectors.toMap(Article::id, Function.identity()));
        List<UUID> deleted = new ArrayList<>();
        List<UUID> skipped = new ArrayList<>();
        List<UUID> images = new ArrayList<>();
        List<ArticleKey> announced = new ArrayList<>();
        // Always the same order, so two deletions of the same articles wait for each other and never block each other.
        for (UUID id : new TreeSet<>(seen.keySet())) {
            Article article = editable.get(id);
            if (article != null && SeenArticle.of(article).equals(seen.get(id))
                    && articles.delete(id, article.version())) {
                deleted.add(id);
                images.addAll(article.images());
                if (article.released() != null) {
                    announced.add(ArticleKey.of(article));
                }
            } else {
                skipped.add(id);
            }
        }
        log.info("Articles deleted. deleted={} skipped={} profile={}", deleted, skipped.size(), caller.profileId());
        if (!deleted.isEmpty()) {
            events.publish(new ArticlesDeleted(deleted.size()));
        }
        announced.forEach(events::deleted);
        return new ArticleDeletion(deleted, skipped, images);
    }
}
