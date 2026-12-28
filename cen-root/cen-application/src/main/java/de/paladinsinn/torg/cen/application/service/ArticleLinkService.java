/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleLinkCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads the links to operatives of the articles that were stored before their links were (ADR-065). SQL cannot read them,
 * because only the rendering knows the addresses.
 */
@Slf4j
public class ArticleLinkService implements ArticleLinkCommand {
    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final OperativeLinkReader reader;
    private final Clock clock;

    /**
     * @param articles the articles.
     * @param sources  the source copies.
     * @param links    the links of the rendered variants.
     * @param clock    the clock.
     */
    public ArticleLinkService(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                              final ArticleLinks links, final Clock clock) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.reader = new OperativeLinkReader(links);
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public List<UUID> findUnread() {
        return articles.findWithUnreadLinks();
    }

    @Override
    public boolean readLinks(final UUID article) {
        Optional<Article> unread = articles.lockWithUnreadLinks(article);
        unread.map(reader::read).ifPresent(read -> {
            long allowed = sources.findAll(read.linkedOperatives()).stream().filter(SourceObject::isUsable).count();
            articles.save(allowed == read.linkedOperatives().size() ? read
                    : read.noticed(SourceNotice.SOURCE_CONSENT_ENDED, clock.instant()));
            log.info("Links to operatives read. article={} operatives={} allowed={}", article,
                    read.linkedOperatives().size(), allowed);
        });
        return unread.isPresent();
    }
}
