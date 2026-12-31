/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * In-memory stores of the driven ports for the tests of the use cases.
 */
final class InMemoryStores {
    private InMemoryStores() {
    }

    /** The addresses of the Markdown links of the text, as if it were rendered. */
    static final ArticleLinks LINKS = variant -> Pattern.compile("\\]\\(([^)]*)\\)").matcher(variant.text()).results()
            .map(found -> found.group(1)).toList();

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
        public Optional<SourceRecord> lock(final SourceRef ref) {
            return find(ref);
        }

        @Override
        public List<SourceObject> lockAll(final Collection<SourceRef> refs) {
            return findAll(refs);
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

        @Override
        public List<SourceRecord> findByParent(final UUID parent) {
            return records.values().stream().filter(record -> parent.equals(record.source().parentId())).toList();
        }

        @Override
        public void forgetTeamMember(final UUID operative) {
            records.replaceAll((ref, record) -> new SourceRecord(record.source().keepingTeam(
                    record.source().team().stream().map(TeamMember::operative)
                            .filter(member -> !member.equals(operative)).collect(Collectors.toSet())),
                    record.received(), record.consentEnded()));
        }
    }

    /** The articles; a save increments the version like the persistence adapter. */
    static class Articles implements ArticlePersistencePort {
        final Map<UUID, Article> articles = new LinkedHashMap<>();
        /** The articles whose links are not read yet. */
        final Set<UUID> unread = new HashSet<>();

        @Override
        public Optional<Article> findById(final UUID id) {
            return Optional.ofNullable(articles.get(id));
        }

        @Override
        public List<Article> findAll(final Collection<UUID> ids) {
            return articles.values().stream().filter(article -> ids.contains(article.id())).toList();
        }

        @Override
        public List<Article> findBySource(final SourceRef source) {
            return articles.values().stream().filter(article -> article.source().equals(source)).toList();
        }

        @Override
        public List<Article> findLinkingTo(final SourceRef operative) {
            return articles.values().stream().filter(article -> article.linkedOperatives().contains(operative)).toList();
        }

        @Override
        public List<UUID> findWithUnreadLinks() {
            return List.copyOf(unread);
        }

        @Override
        public Optional<Article> lockWithUnreadLinks(final UUID id) {
            return unread.remove(id) ? findById(id) : Optional.empty();
        }

        @Override
        public List<Article> findPage(final ArticleFilter filter, final int page, final int size) {
            return found(filter).sorted(Comparator.comparing(Article::state)
                    .thenComparing(Article::modified, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(Article::id)).skip((long) (page - 1) * size).limit(size).toList();
        }

        @Override
        public Map<ArticleState, Long> countByState(final ArticleFilter filter) {
            return found(filter).collect(Collectors.groupingBy(Article::state, Collectors.counting()));
        }

        private Stream<Article> found(final ArticleFilter filter) {
            return articles.values().stream().filter(article -> article.faction().equals(filter.faction())
                    && filter.states().contains(article.state())
                    && (filter.kind() == null || filter.kind() == article.source().kind())
                    && (!filter.notice() || article.notice() != null));
        }

        @Override
        public List<Article> findByFactionAndState(final String faction, final ArticleState state) {
            return found(new ArticleFilter(faction, Set.of(state), null, false)).toList();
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
        public boolean delete(final UUID id, final int version) {
            return articles.values().removeIf(article -> article.id().equals(id) && article.version() == version);
        }

        /** Stores an article as it is. */
        final List<SourceRef> forgottenOperatives = new ArrayList<>();

        @Override
        public void forgetNaming(final SourceRef operative) {
            forgottenOperatives.add(operative);
        }

        Article put(final Article article) {
            articles.put(article.id(), article);
            return article;
        }
    }

    /** The copy of the campaign; empty at first. */
    static final class Campaigns implements CampaignPersistencePort {
        private Campaign campaign;

        @Override
        public Optional<Campaign> find() {
            return Optional.ofNullable(campaign);
        }

        @Override
        public boolean advance(final Campaign next) {
            if (campaign != null && campaign.version() >= next.version()) {
                return false;
            }
            campaign = next;
            return true;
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
