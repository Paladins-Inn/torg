/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleAuthorCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticleAuthorPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Keeps the names of the authors of the articles (ADR-071): a renamed profile renames its author entries, and the purge of
 * a profile keeps the names and removes only the reference to the profile. A rename stores each article, so its version
 * grows, and a released article announces the change to other systems ({@code cen.article.updated}), like every other
 * change that a reader sees.
 */
@Slf4j
public class ArticleAuthorService implements ArticleAuthorCommand {
    private final ArticleAuthorPort authors;
    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final ArticleEventPort events;

    /**
     * @param authors  the author entries of the articles.
     * @param articles the articles.
     * @param sources  the source copies, for the dates of an announced article.
     * @param events   the announcements of the released articles.
     */
    public ArticleAuthorService(final ArticleAuthorPort authors, final ArticlePersistencePort articles,
                                final SourcePersistencePort sources, final ArticleEventPort events) {
        this.authors = Objects.requireNonNull(authors, "authors");
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    public void profileRenamed(final UUID profile, final String name) {
        Objects.requireNonNull(profile, "profile");
        if (name == null || name.isBlank()) {
            return;
        }
        int renamed = 0;
        for (Article article : articles.findAll(authors.articlesOf(profile))) {
            Article changed = article.withAuthor(profile, name);
            if (changed != article) {
                renamed++;
                Article saved = articles.save(changed);
                if (saved.state() == ArticleState.RELEASED) {
                    events.updated(PublishedArticle.of(saved,
                            sources.findAll(List.of(saved.source())).stream().findFirst().orElse(null)));
                }
            }
        }
        log.info("Authors of articles renamed. profile={} articles={}", profile, renamed);
    }

    @Override
    public void profilePurged(final UUID profile) {
        Objects.requireNonNull(profile, "profile");
        log.info("Authors of articles kept without their profile. profile={} entries={}", profile,
                authors.release(profile));
    }
}
