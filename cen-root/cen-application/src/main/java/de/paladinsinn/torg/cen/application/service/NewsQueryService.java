/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.application.port.in.NewsSection;
import de.paladinsinn.torg.cen.application.port.in.TickerItem;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The public pages of Core Earth News (ADR-065). Only released articles become teasers and detail views, and the
 * ticker shows only names of source objects that the DCIS shows publicly.
 */
public class NewsQueryService implements NewsQuery {
    /** The kinds of the column sections, in their order. */
    public static final List<SourceKind> SECTION_KINDS = List.of(SourceKind.MISSION, SourceKind.NOTE_TO_OPERATIVES,
            SourceKind.REPORT, SourceKind.BRIEFING, SourceKind.OPERATIVE);
    /** The number of teasers above the lead article. */
    public static final int DECISION_POINT_TEASERS = 3;

    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final FactionCatalogue factions;
    private final Clock clock;
    private final int tickerSize;

    /**
     * @param articles   the articles.
     * @param sources    the source copies.
     * @param factions   the faction catalogue.
     * @param clock      the clock.
     * @param tickerSize the largest number of ticker items.
     */
    public NewsQueryService(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                            final FactionCatalogue factions, final Clock clock, final int tickerSize) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.factions = Objects.requireNonNull(factions, "factions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tickerSize = tickerSize;
    }

    @Override
    public List<String> factions() {
        return factions.slugs();
    }

    @Override
    public Optional<MainPageView> mainPage(final String faction, final String language) {
        if (!factions.contains(faction)) {
            return Optional.empty();
        }
        List<Article> own = articles.findByFactionAndState(faction, ArticleState.RELEASED);
        List<Article> points = new ArrayList<>(own.stream().filter(NewsQueryService::isDecisionPoint).toList());
        points.addAll(defaultDecisionPoints(faction, points));
        List<Article> drafts = articles.findByFactionAndState(faction, ArticleState.DRAFT).stream()
                .filter(article -> article.source().kind().isTickerKind()).toList();

        List<Article> all = new ArrayList<>(own);
        all.addAll(points);
        all.addAll(drafts);
        Map<SourceRef, SourceObject> known = load(all);

        List<ArticleTeaser> pointTeasers = points.stream()
                .flatMap(article -> teaser(article, known, language).stream())
                .sorted(Comparator.comparing(ArticleTeaser::happened, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ArticleTeaser::released, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        ArticleTeaser lead = pointTeasers.isEmpty() ? null : pointTeasers.getFirst();
        List<ArticleTeaser> row = pointTeasers.stream().skip(1).limit(DECISION_POINT_TEASERS).toList();

        List<NewsSection> sections = new ArrayList<>();
        for (SourceKind kind : SECTION_KINDS) {
            List<ArticleTeaser> teasers = own.stream().filter(article -> article.source().kind() == kind)
                    .flatMap(article -> teaser(article, known, language).stream())
                    .sorted(Comparator.comparing(ArticleTeaser::released,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
            if (!teasers.isEmpty()) {
                sections.add(new NewsSection(kind, teasers));
            }
        }
        return Optional.of(new MainPageView(faction, ticker(drafts, known), row, lead, sections));
    }

    @Override
    public Optional<ArticleDetailView> article(final UUID id, final String faction, final String language) {
        Optional<Article> found = articles.findById(id).filter(article -> article.state() == ArticleState.RELEASED);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Article article = found.get();
        String page = faction == null ? article.faction() : faction;
        if (!page.equals(article.faction()) && !isDefaultFor(article, page)) {
            return Optional.empty();
        }
        return article.readerVariant(language).map(resolved -> ArticleDetailView.of(article, page, resolved,
                load(List.of(article)).values().stream().findFirst().map(SourceObject::happened).orElse(null)));
    }

    /**
     * The default article of a decision point: a released article of {@code delphi-council}, shown for a faction of
     * the catalogue that has no released article of its own about the decision point.
     */
    private boolean isDefaultFor(final Article article, final String faction) {
        if (!isDecisionPoint(article) || !FactionCatalogue.DEFAULT.equals(article.faction())
                || !factions.contains(faction)) {
            return false;
        }
        return articles.findBySource(article.source()).stream()
                .noneMatch(other -> other.faction().equals(faction) && other.state() == ArticleState.RELEASED);
    }

    private List<Article> defaultDecisionPoints(final String faction, final List<Article> own) {
        if (FactionCatalogue.DEFAULT.equals(faction)) {
            return List.of();
        }
        Set<SourceRef> covered = own.stream().map(Article::source).collect(Collectors.toSet());
        return articles.findByFactionAndState(FactionCatalogue.DEFAULT, ArticleState.RELEASED).stream()
                .filter(NewsQueryService::isDecisionPoint)
                .filter(article -> !covered.contains(article.source()))
                .toList();
    }

    private List<TickerItem> ticker(final List<Article> drafts, final Map<SourceRef, SourceObject> known) {
        Instant now = clock.instant();
        return drafts.stream().map(article -> known.get(article.source())).filter(Objects::nonNull)
                .filter(source -> source.isPublicInDcis(now))
                .map(source -> new TickerItem(source.ref().kind(), source.ref().id(), source.name(), source.happened()))
                .sorted(Comparator.comparing(TickerItem::happened, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(tickerSize)
                .toList();
    }

    private Map<SourceRef, SourceObject> load(final Collection<Article> list) {
        Set<SourceRef> refs = list.stream().map(Article::source).collect(Collectors.toSet());
        return sources.findAll(refs).stream()
                .collect(Collectors.toMap(SourceObject::ref, Function.identity()));
    }

    private static Optional<ArticleTeaser> teaser(final Article article, final Map<SourceRef, SourceObject> known,
                                                  final String language) {
        SourceObject source = known.get(article.source());
        Instant happened = source == null ? null : source.happened();
        return article.readerVariant(language).map(resolved -> ArticleTeaser.of(article, resolved, happened));
    }

    private static boolean isDecisionPoint(final Article article) {
        return article.source().kind() == SourceKind.DECISION_POINT;
    }
}
