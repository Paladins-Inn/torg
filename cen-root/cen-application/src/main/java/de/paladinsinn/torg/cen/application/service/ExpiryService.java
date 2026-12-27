/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ExpiryCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Deletes the expired drafts and the source copies whose retention is over (ADR-065). An unedited draft expires
 * {@code expiry} after its last change; drafts of decision points never expire. A source copy without article goes
 * {@code retention} after its last event.
 */
@Slf4j
public class ExpiryService implements ExpiryCommand {
    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final Clock clock;
    private final Duration expiry;
    private final Duration retention;

    /**
     * @param articles  the articles.
     * @param sources   the source copies.
     * @param clock     the clock.
     * @param expiry    the lifetime of unedited drafts ({@code cen.drafts.expiry}).
     * @param retention the retention of source copies without article ({@code cen.sources.retention}).
     */
    public ExpiryService(final ArticlePersistencePort articles, final SourcePersistencePort sources, final Clock clock,
                         final Duration expiry, final Duration retention) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.expiry = Objects.requireNonNull(expiry, "expiry");
        this.retention = Objects.requireNonNull(retention, "retention");
    }

    @Override
    public ExpiryResult expire() {
        Instant now = clock.instant();
        int drafts = 0;
        for (Article article : articles.findUneditedDrafts()) {
            // An editor may have saved the draft since it was read: only the unchanged version goes.
            if (article.isExpired(now, expiry) && articles.delete(article.id(), article.version())) {
                drafts++;
            }
        }
        int removed = sources.deleteWithoutArticlesReceivedBefore(now.minus(retention));
        log.info("Expiry finished. drafts={} sources={}", drafts, removed);
        return new ExpiryResult(drafts, removed);
    }
}
