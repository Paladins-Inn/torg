/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ArticlePreview;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.DcisLinkOption;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleSummary;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleKey;
import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.EditorNames;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged.Change;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The use cases of the editors (ADR-065). Every command and query checks the scope of the editor: an article of a
 * faction that the editor does not edit answers like a missing one. Every command that stored its change publishes one
 * {@link ArticleChanged}; a refused command publishes none. A release, a withdrawal, and a change of a released article
 * that a reader sees are also announced to other systems ({@link ArticleEventPort}).
 */
@Slf4j
public class ArticleEditorService implements ArticleEditorCommand, ArticleEditorQuery {
    /** The largest number of options of the DCIS link picker. */
    public static final int MAX_LINK_OPTIONS = 50;

    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final FactionCatalogue factions;
    private final LinkPolicy links;
    private final Clock clock;
    private final Duration expiry;
    private final OperativeLinkReader reader;
    private final ArticleEventPort events;
    private final EditorNames names;

    /**
     * @param articles the articles.
     * @param sources  the source copies.
     * @param factions the faction catalogue.
     * @param links    the link rules.
     * @param clock    the clock.
     * @param expiry   the lifetime of unedited drafts ({@code cen.drafts.expiry}), for the work list.
     * @param articleLinks the links of the rendered variants.
     * @param events   the events of the changes.
     */
    public ArticleEditorService(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                                final FactionCatalogue factions, final LinkPolicy links, final Clock clock,
                                final Duration expiry, final ArticleLinks articleLinks,
                                final ArticleEventPort events) {
        this(articles, sources, factions, links, clock, expiry, articleLinks, events, EditorNames.NONE);
    }

    /**
     * @param articles     the articles.
     * @param sources      the source copies.
     * @param factions     the faction catalogue.
     * @param links        the link rules.
     * @param clock        the clock.
     * @param expiry       the lifetime of unedited drafts ({@code cen.drafts.expiry}), for the work list.
     * @param articleLinks the links of the rendered variants.
     * @param events       the events of the changes.
     * @param names        the display names of the editors, the names of the authors (ADR-071).
     */
    public ArticleEditorService(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                                final FactionCatalogue factions, final LinkPolicy links, final Clock clock,
                                final Duration expiry, final ArticleLinks articleLinks,
                                final ArticleEventPort events, final EditorNames names) {
        this.names = Objects.requireNonNull(names, "names");
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.factions = Objects.requireNonNull(factions, "factions");
        this.links = Objects.requireNonNull(links, "links");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.expiry = Objects.requireNonNull(expiry, "expiry");
        this.reader = new OperativeLinkReader(articleLinks);
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    public Article saveVariant(final EditorCaller caller, final UUID article, final SeenArticle seen,
                               final ArticleVariant variant) {
        return changeSeen(Change.SAVED, caller, article, seen,
                (current, now) -> withoutNewNames(current, reader.read(current.withVariant(variant, now))));
    }

    @Override
    public Article saveContent(final EditorCaller caller, final UUID article, final SeenArticle seen,
                               final ArticleVariant variant, final UUID titleImage) {
        return saveContents(caller, article, seen, List.of(variant), titleImage);
    }

    @Override
    public Article saveContents(final EditorCaller caller, final UUID article, final SeenArticle seen,
                                final List<ArticleVariant> variants, final UUID titleImage) {
        return changeSeen(Change.SAVED, caller, article, seen, (current, now) -> {
            Article changed = current.withTitleImage(titleImage, now);
            for (ArticleVariant variant : variants) {
                changed = changed.withVariant(variant, now);
            }
            return withoutNewNames(current, reader.read(changed));
        });
    }

    @Override
    public Article deleteVariant(final EditorCaller caller, final UUID article, final SeenArticle seen,
                                 final String language) {
        return changeSeen(Change.VARIANT_DELETED, caller, article, seen,
                (current, now) -> reader.read(current.withoutVariant(language, now)));
    }

    @Override
    public Article attachImage(final EditorCaller caller, final UUID article, final SeenArticle seen, final UUID image) {
        Objects.requireNonNull(image, "image");
        return changeSeen(Change.IMAGE_ADDED, caller, article, seen,
                (current, now) -> current.attachImage(image, now));
    }

    @Override
    public Article detachImage(final EditorCaller caller, final UUID article, final SeenArticle seen, final UUID image) {
        Objects.requireNonNull(image, "image");
        return changeSeen(Change.IMAGE_REMOVED, caller, article, seen,
                (current, now) -> current.detachImage(image, now));
    }

    @Override
    public Article setTitleImage(final EditorCaller caller, final UUID article, final SeenArticle seen, final UUID image) {
        return changeSeen(Change.SAVED, caller, article, seen,
                (current, now) -> current.withTitleImage(image, now));
    }

    @Override
    public Article release(final EditorCaller caller, final UUID article, final SeenArticle seen) {
        return changeSeen(Change.RELEASED, caller, article, seen, (current, now) -> {
            Article released = reader.read(current.release(now));
            requireConsents(released, released.namedOperatives());
            return released;
        });
    }

    @Override
    public Article withdraw(final EditorCaller caller, final UUID article) {
        return change(Change.WITHDRAWN, caller, article, Article::withdraw);
    }

    @Override
    public Article setAiLabelHidden(final EditorCaller caller, final UUID article, final SeenArticle seen,
                                    final boolean hidden) {
        return changeSeen(Change.SAVED, caller, article, seen, (current, now) -> current.withAiLabelHidden(hidden));
    }

    @Override
    public Article acknowledgeNotice(final EditorCaller caller, final UUID article, final SeenArticle seen) {
        return change(Change.NOTICE_ACKNOWLEDGED, caller, article, (current, now) -> {
            requireSeen(article, current.notice() == seen.notice());
            return current.acknowledgeNotice(now);
        });
    }

    @Override
    public List<String> editableFactions(final EditorCaller caller) {
        return factions.slugs().stream().filter(caller::mayEdit).toList();
    }

    @Override
    public WorkList articles(final EditorCaller caller, final ArticleFilter filter, final int page, final int size) {
        if (!factions.contains(filter.faction()) || !caller.mayEdit(filter.faction())) {
            return WorkList.EMPTY;
        }
        // One query counts the articles of the shown tab and of the other one.
        Map<ArticleState, Long> counts = articles.countByState(
                new ArticleFilter(filter.faction(), null, filter.kind(), filter.notice()));
        long total = WorkList.count(counts, filter.states());
        int pages = (int) Math.max(1, Math.ceilDiv(total, size));
        int shown = Math.clamp(page, 1, pages);
        List<Article> found = articles.findPage(filter, shown, size);
        return new WorkList(summaries(found), shown, pages, total, counts);
    }

    @Override
    public List<EditorArticleSummary> summaries(final EditorCaller caller, final Collection<UUID> ids) {
        List<UUID> order = List.copyOf(ids);
        return summaries(articles.findAll(ids).stream().filter(article -> caller.mayEdit(article.faction()))
                .sorted(Comparator.comparingInt(article -> order.indexOf(article.id()))).toList());
    }

    private List<EditorArticleSummary> summaries(final List<Article> found) {
        Map<SourceRef, SourceObject> known = sources.findAll(found.stream().map(Article::source).toList()).stream()
                .collect(Collectors.toMap(SourceObject::ref, Function.identity()));
        return found.stream().map(article -> summary(article, known.get(article.source()))).toList();
    }

    @Override
    public Optional<EditorArticleView> article(final EditorCaller caller, final UUID article) {
        return articles.findById(article).filter(found -> caller.mayEdit(found.faction())).map(found -> {
            SourceObject source = sources.findAll(List.of(found.source())).stream().findFirst().orElse(null);
            return new EditorArticleView(found, source, links.dcisUrl(found.source()), team(source));
        });
    }

    /** The members of the team of a debrief or report with the names of their operatives (ADR-065). */
    private List<EditorArticleView.TeamEntry> team(final SourceObject source) {
        if (source == null || source.team().isEmpty()) {
            return List.of();
        }
        Map<SourceRef, SourceObject> operatives = sources.findAll(source.team().stream().map(TeamMember::ref).toList())
                .stream().collect(Collectors.toMap(SourceObject::ref, Function.identity()));
        return source.team().stream().map(member -> {
            SourceObject operative = operatives.get(member.ref());
            return new EditorArticleView.TeamEntry(operative == null ? null : operative.name(),
                    links.dcisUrl(member.ref()), member.outcome(), member.description(),
                    operative != null && operative.coversAiProcessing());
        }).toList();
    }

    @Override
    public Optional<ArticlePreview> preview(final EditorCaller caller, final UUID article,
                                            final ArticleVariant variant, final UUID titleImage) {
        return article(caller, article).map(view -> {
            Article stored = view.article();
            Map<String, ArticleVariant> variants = new HashMap<>(stored.variants());
            variants.put(variant.language(), variant);
            Article draft = stored.toBuilder().variants(variants)
                    .titleImage(stored.images().contains(titleImage) ? titleImage : null)
                    .released(stored.state() == ArticleState.RELEASED ? stored.released() : clock.instant()).build();
            Article.ResolvedVariant resolved = new Article.ResolvedVariant(variant, false);
            return new ArticlePreview(ArticleTeaser.of(draft, resolved, view.source()),
                    ArticleDetailView.of(draft, draft.faction(), resolved, view.source()));
        });
    }

    @Override
    public List<DcisLinkOption> dcisLinks(final EditorCaller caller, final String text, final int limit) {
        List<String> editable = editableFactions(caller);
        if (editable.isEmpty()) {
            return List.of();
        }
        int bounded = Math.clamp(limit, 1, MAX_LINK_OPTIONS);
        return sources.search(Objects.toString(text, "").strip(), editable, clock.instant(), bounded).stream()
                .map(this::option)
                .toList();
    }

    @Override
    public boolean isCodexLink(final String url) {
        return links.isCodexLink(url);
    }

    @Override
    public String dcisUrl(final SourceRef source) {
        return links.dcisUrl(source);
    }

    @Override
    public Set<SourceRef> linkedOperatives(final ArticleVariant variant) {
        return reader.operatives(List.of(variant));
    }

    /** Readers see a change of a released article at once, so it must not link another operative without a consent. */
    private Article withoutNewNames(final Article before, final Article after) {
        if (after.state() == ArticleState.RELEASED) {
            Set<SourceRef> added = new LinkedHashSet<>(after.linkedOperatives());
            added.removeAll(before.linkedOperatives());
            requireConsents(after, added);
        }
        return after;
    }

    /**
     * Checks the consents of the handlers with the source copies, never with the notice (ADR-065). An operative without
     * a copy counts as an operative without a consent. The copies stay unchanged until the change of the article is
     * stored, so the event that ends a consent waits and finds the article.
     */
    private void requireConsents(final Article article, final Set<SourceRef> operatives) {
        Set<SourceRef> allowed = sources.lockAll(operatives).stream().filter(SourceObject::isUsable)
                .map(SourceObject::ref).collect(Collectors.toSet());
        List<SourceRef> missing = operatives.stream().filter(operative -> !allowed.contains(operative)).toList();
        if (missing.isEmpty()) {
            return;
        }
        log.info("Article needs the consent for operatives. article={} missing={}", article.id(), missing.size());
        throw new ArticleRuleException(missing.contains(article.source()) ? ArticleRuleException.OPERATIVE_CONSENT
                : ArticleRuleException.LINK_CONSENT, missing);
    }

    private DcisLinkOption option(final SourceObject source) {
        return new DcisLinkOption(source.ref().kind(), source.ref().id(), source.name(), links.dcisUrl(source.ref()));
    }

    /** Changes the content or releases it: the page of the editor showed the present state and the present notice. */
    private Article changeSeen(final Change change, final EditorCaller caller, final UUID id, final SeenArticle seen,
                               final BiFunction<Article, Instant, Article> command) {
        return change(change, caller, id, (current, now) -> {
            requireSeen(id, seen.equals(SeenArticle.of(current)));
            return command.apply(current, now);
        });
    }

    private static void requireSeen(final UUID article, final boolean seen) {
        if (!seen) {
            throw new ConcurrentArticleChangeException(article);
        }
    }

    private Article change(final Change change, final EditorCaller caller, final UUID id,
                           final BiFunction<Article, Instant, Article> command) {
        Article current = articles.findById(id).filter(found -> caller.mayEdit(found.faction()))
                .orElseThrow(() -> new ArticleNotFoundException(id));
        Article saved = articles.save(authored(command.apply(current, clock.instant()), caller));
        log.info("Article changed. article={} state={} profile={}", id, saved.state(), caller.profileId());
        events.publish(new ArticleChanged(id, change));
        announce(change, current, saved);
        return saved;
    }

    /** Announces what readers see: drafts and edited articles announce nothing. */
    private void announce(final Change change, final Article before, final Article after) {
        if (change == Change.WITHDRAWN) {
            events.withdrawn(ArticleKey.of(after));
            return;
        }
        if (after.state() != ArticleState.RELEASED) {
            return;
        }
        SourceObject source = sources.findAll(List.of(after.source())).stream().findFirst().orElse(null);
        PublishedArticle published = PublishedArticle.of(after, source);
        if (change == Change.RELEASED) {
            events.released(published);
        } else if (!published.sameContent(PublishedArticle.of(before, source))) {
            events.updated(published);
        }
    }

    /** Every editor who saves a change is an author (ADR-071); events and jobs never come here. */
    private Article authored(final Article changed, final EditorCaller caller) {
        UUID profile = caller.profileId();
        return profile == null ? changed
                : names.displayName(profile).map(name -> changed.withAuthor(profile, name)).orElse(changed);
    }

    private EditorArticleSummary summary(final Article article, final SourceObject source) {
        String title = article.variantFor(ArticleLanguage.DEFAULT).map(resolved -> resolved.variant().title())
                .orElse("");
        return new EditorArticleSummary(article.id(), article.faction(), article.source().kind(),
                article.source().id(), title, article.state(), article.edited(), article.notice(),
                article.modified(), source == null ? null : source.ced(),
                source == null ? null : source.happened(), article.expires(expiry).orElse(null),
                article.sortedVariants().stream().map(ArticleVariant::language).toList());
    }
}
