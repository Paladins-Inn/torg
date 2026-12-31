/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.application.port.in.TickerItem;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The public pages of Core Earth News (ADR-065). Only released articles become teasers and detail views, and the
 * ticker shows only names of source objects that the DCIS shows publicly.
 */
public class NewsQueryService implements NewsQuery {
    /** The number of notes to operatives on the main page. */
    public static final int NOTES = 4;
    /** The number of decision points on the main page. */
    public static final int DECISION_POINTS = 3;
    /** The number of missions, reports, and debriefs together on the main page. */
    public static final int ACTIVITIES = 8;
    /** The kinds with an area of their own on the main page. */
    private static final Set<SourceKind> MAIN_PAGE_KINDS = Set.of(SourceKind.NOTE_TO_OPERATIVES,
            SourceKind.DECISION_POINT, SourceKind.MISSION, SourceKind.REPORT, SourceKind.DEBRIEF);
    /** The latest release first; the id makes the order total, so the pages of a category never overlap. */
    private static final Comparator<ArticleTeaser> BY_RELEASE = Comparator
            .comparing(ArticleTeaser::released, Comparator.nullsLast(Comparator.<Instant>reverseOrder()))
            .thenComparing(ArticleTeaser::articleId);

    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final CampaignPersistencePort campaigns;
    private final FactionCatalogue factions;
    private final Clock clock;
    private final int tickerSize;
    private final RandomGenerator random;

    /**
     * @param articles   the articles.
     * @param sources    the source copies.
     * @param campaigns  the copy of the campaign.
     * @param factions   the faction catalogue.
     * @param clock      the clock.
     * @param tickerSize the largest number of ticker items.
     * @param random     the source of the random choice of the notes to operatives; requests use it in parallel.
     */
    public NewsQueryService(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                            final CampaignPersistencePort campaigns, final FactionCatalogue factions, final Clock clock,
                            final int tickerSize, final RandomGenerator random) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.campaigns = Objects.requireNonNull(campaigns, "campaigns");
        this.factions = Objects.requireNonNull(factions, "factions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tickerSize = tickerSize;
        this.random = Objects.requireNonNull(random, "random");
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
        List<Article> readable = readable(faction);
        List<Article> drafts = articles.findByFactionAndState(faction, ArticleState.DRAFT).stream()
                .filter(article -> article.source().kind().isTickerKind()).toList();
        Map<SourceRef, SourceObject> known = load(Stream.concat(readable.stream(), drafts.stream()).toList());

        List<ArticleTeaser> teasers = teasers(readable, known, language);
        ArticleTeaser lead = teasers.isEmpty() ? null : teasers.getFirst();
        List<ArticleTeaser> rest = teasers.stream().skip(1).toList();

        List<ArticleTeaser> notes = new ArrayList<>(ofKinds(rest, SourceKind.NOTE_TO_OPERATIVES).toList());
        Collections.shuffle(notes, random);
        notes = notes.stream().limit(NOTES).toList();
        // The sort is stable, so decision points of the same day and time keep the order of their release.
        List<ArticleTeaser> points = ofKinds(rest, SourceKind.DECISION_POINT)
                .sorted(latest(ArticleTeaser::ced, ArticleTeaser::happened))
                .limit(DECISION_POINTS).toList();
        List<ArticleTeaser> activities = ofKinds(rest, SourceKind.MISSION, SourceKind.REPORT, SourceKind.DEBRIEF)
                .limit(ACTIVITIES).toList();

        Set<UUID> shown = Stream.of(notes, points, activities).flatMap(List::stream).map(ArticleTeaser::articleId)
                .collect(Collectors.toSet());
        Set<SourceKind> more = rest.stream().filter(teaser -> !shown.contains(teaser.articleId()))
                .map(ArticleTeaser::kind).filter(MAIN_PAGE_KINDS::contains).collect(Collectors.toSet());
        return Optional.of(new MainPageView(faction, ticker(drafts, known), notes, lead, points, activities, more,
                teasers.stream().anyMatch(teaser -> teaser.kind() == SourceKind.BRIEFING)));
    }

    @Override
    public Optional<CategoryView> category(final String faction, final SourceKind kind, final String language,
                                           final int page, final int size) {
        return factions.contains(faction)
                ? Optional.of(CategoryView.of(released(faction, kind, language), page, size)) : Optional.empty();
    }

    @Override
    public Optional<List<ArticleTeaser>> calendar(final String faction, final SourceKind kind, final String language,
                                                  final LocalDate from, final LocalDate to) {
        if (!factions.contains(faction)) {
            return Optional.empty();
        }
        return Optional.of(released(faction, kind, language).stream()
                .filter(teaser -> teaser.ced() != null && !teaser.ced().isBefore(from) && teaser.ced().isBefore(to))
                .sorted(Comparator.comparing(ArticleTeaser::ced)
                        .thenComparing(ArticleTeaser::happened, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList());
    }

    /** The released articles of a kind on the pages of a faction, the latest release first. */
    @Override
    public LocalDate currentCed() {
        return campaigns.currentCed();
    }

    private static <T> Comparator<T> latest(final Function<T, LocalDate> ced, final Function<T, Instant> happened) {
        return Comparator.comparing(ced, Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
                .thenComparing(happened, Comparator.nullsLast(Comparator.reverseOrder()));
    }

    private List<ArticleTeaser> released(final String faction, final SourceKind kind, final String language) {
        List<Article> found = readable(faction).stream().filter(article -> article.source().kind() == kind).toList();
        return teasers(found, load(found), language);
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
                load(List.of(article)).values().stream().findFirst().orElse(null)));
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

    /**
     * The released articles of the faction, and the default articles of the decision points that it has no released
     * article of its own about.
     */
    private List<Article> readable(final String faction) {
        List<Article> own = articles.findByFactionAndState(faction, ArticleState.RELEASED);
        if (FactionCatalogue.DEFAULT.equals(faction)) {
            return own;
        }
        Set<SourceRef> covered = own.stream().map(Article::source).collect(Collectors.toSet());
        return Stream.concat(own.stream(),
                articles.findByFactionAndState(FactionCatalogue.DEFAULT, ArticleState.RELEASED).stream()
                        .filter(NewsQueryService::isDecisionPoint)
                        .filter(article -> !covered.contains(article.source()))).toList();
    }

    private List<TickerItem> ticker(final List<Article> drafts, final Map<SourceRef, SourceObject> known) {
        Instant now = clock.instant();
        return drafts.stream().map(article -> known.get(article.source())).filter(Objects::nonNull)
                .filter(source -> source.isPublicInDcis(now))
                .map(source -> new TickerItem(source.ref().kind(), source.ref().id(), source.name(), source.ced(),
                        source.happened()))
                .sorted(latest(TickerItem::ced, TickerItem::happened))
                .limit(tickerSize)
                .toList();
    }

    private Map<SourceRef, SourceObject> load(final Collection<Article> list) {
        Set<SourceRef> refs = list.stream().map(Article::source).collect(Collectors.toSet());
        return sources.findAll(refs).stream()
                .collect(Collectors.toMap(SourceObject::ref, Function.identity()));
    }

    /** The teasers of the articles with a variant for the reader, the latest release first. */
    private static List<ArticleTeaser> teasers(final List<Article> list, final Map<SourceRef, SourceObject> known,
                                               final String language) {
        return list.stream().flatMap(article -> {
            SourceObject source = known.get(article.source());
            return article.readerVariant(language).map(resolved -> ArticleTeaser.of(article, resolved, source)).stream();
        }).sorted(BY_RELEASE).toList();
    }

    private static Stream<ArticleTeaser> ofKinds(final List<ArticleTeaser> teasers, final SourceKind... kinds) {
        Set<SourceKind> wanted = Set.of(kinds);
        return teasers.stream().filter(teaser -> wanted.contains(teaser.kind()));
    }

    private static boolean isDecisionPoint(final Article article) {
        return article.source().kind() == SourceKind.DECISION_POINT;
    }
}
