/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * In-memory stores of the driven ports for the tests of the use cases.
 */
final class InMemoryStores {
    private InMemoryStores() {
    }

    /** The source copies. */
    static final class Sources implements SourcePersistencePort {
        final Map<SourceRef, SourceRecord> records = new LinkedHashMap<>();
        Instant retentionEnd;

        @Override
        public Optional<SourceRecord> find(final SourceRef ref) {
            return Optional.ofNullable(records.get(ref));
        }

        @Override
        public void save(final SourceRecord record) {
            records.put(record.source().ref(), record);
        }

        @Override
        public List<SourceObject> findAll(final Collection<SourceRef> refs) {
            return refs.stream().filter(records::containsKey).map(ref -> records.get(ref).source()).toList();
        }

        @Override
        public List<SourceObject> search(final String text, final Collection<String> factions, final Instant now,
                                         final int limit) {
            return records.values().stream().map(SourceRecord::source)
                    .filter(source -> source.isLinkableFor(factions, now))
                    .filter(source -> source.name().toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT)))
                    .sorted(Comparator.comparing(SourceObject::name)).limit(limit).toList();
        }

        @Override
        public int deleteWithoutArticlesReceivedBefore(final Instant before) {
            retentionEnd = before;
            return 1;
        }
    }

    /** The articles; a save increments the version like the persistence adapter. */
    static final class Articles implements ArticlePersistencePort {
        final Map<UUID, Article> articles = new LinkedHashMap<>();

        @Override
        public Optional<Article> findById(final UUID id) {
            return Optional.ofNullable(articles.get(id));
        }

        @Override
        public List<Article> findBySource(final SourceRef source) {
            return articles.values().stream().filter(article -> article.source().equals(source)).toList();
        }

        @Override
        public List<Article> findByFaction(final String faction) {
            return articles.values().stream().filter(article -> article.faction().equals(faction)).toList();
        }

        @Override
        public List<Article> findByFactionAndState(final String faction, final ArticleState state) {
            return findByFaction(faction).stream().filter(article -> article.state() == state).toList();
        }

        @Override
        public List<Article> findUneditedDrafts() {
            return new ArrayList<>(articles.values().stream().filter(Article::isUneditedDraft).toList());
        }

        @Override
        public Article save(final Article article) {
            Article saved = articles.containsKey(article.id())
                    ? article.toBuilder().version(article.version() + 1).build() : article;
            articles.put(saved.id(), saved);
            return saved;
        }

        @Override
        public void delete(final UUID id) {
            articles.remove(id);
        }

        /** Stores an article as it is. */
        Article put(final Article article) {
            articles.put(article.id(), article);
            return article;
        }
    }

    /** Draft texts from the name and the summary. */
    static final class Templates implements DraftTemplates {
        @Override
        public ArticleVariant render(final SourceObject source) {
            return ArticleVariant.fitted("en", source.name(), source.summary(), source.summary());
        }
    }
}
