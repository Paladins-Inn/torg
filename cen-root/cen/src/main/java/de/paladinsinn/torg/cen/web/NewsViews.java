/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.image.web.ImageRendition;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turns the views of the use cases into the models of the templates (ADR-065, constitution VI). The teasers and the
 * texts are Markdown: the Markdown renderer and the OWASP sanitiser of torg-content (ADR-054) render them to safe HTML
 * before they reach a template. A text MAY show only the images of its article: the rendering names them in the
 * context attribute {@link CenArticleImageResolver#IMAGES} or, for a teaser, whose title image is already read,
 * {@link CenArticleImageResolver#STORED_IMAGES}.
 */
@Component
public class NewsViews {
    /** The basic EU icon of AI-generated content, black for the light content area (ADR-071). */
    static final String AI_ICON = "/ai/eu-ai-icon-black.svg";
    /** The seconds of one pass of the ticker per entry. */
    static final int TICKER_SECONDS_PER_ENTRY = 6;
    /** The shortest pass of the ticker in seconds. */
    static final int TICKER_MIN_SECONDS = 20;
    /** The aspect ratio of the title images on every page. */
    static final double TITLE_IMAGE_ASPECT = 16.0 / 9;

    /** The part of the id of the heading of the missions and reports. */
    private static final String ACTIVITIES = "activities";

    private final ArticleRenderer renderer;
    private final UserTime time;
    private final ImageQuery images;

    /**
     * @param renderer the Markdown renderer and sanitiser of torg-content.
     * @param time     the dates in the zone and language of the reader.
     * @param images   the framings of the title images.
     */
    public NewsViews(final ArticleRenderer renderer, final UserTime time, final ImageQuery images) {
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.time = Objects.requireNonNull(time, "time");
        this.images = Objects.requireNonNull(images, "images");
    }

    /**
     * @param framings the unsaved framings of images.
     * @return the same views with these framings, for the preview of the editors.
     */
    public NewsViews withFramings(final Map<UUID, ImageFraming> framings) {
        return new NewsViews(renderer, time, id -> images.findDetails(id).map(image ->
                framings.containsKey(id) ? image.toBuilder().framing(framings.get(id)).build() : image));
    }

    /**
     * The framings of all title images of the page come from one query, whatever their number.
     *
     * @param frame the page frame.
     * @param news  the main page of the faction.
     * @return the model of the main page.
     */
    public HomePage home(final CenFrame frame, final MainPageView news) {
        MessageLocalizer t = frame.t();
        List<TickerEntry> ticker = news.ticker().stream()
                .map(item -> new TickerEntry(kind(t, item.kind()), item.name()))
                .toList();
        int seconds = Math.max(TICKER_MIN_SECONDS, TICKER_SECONDS_PER_ENTRY * ticker.size());
        Function<ArticleTeaser, TeaserView> tile = tiles(frame, Stream.of(Stream.ofNullable(news.lead()),
                news.notes().stream(), news.decisionPoints().stream(), news.activities().stream())
                .flatMap(Function.identity()));
        return new HomePage(frame, t.text("home.title", t.label(CenFrames.FACTION, news.faction())), ticker, seconds,
                section(frame, SourceKind.NOTE_TO_OPERATIVES, news.notes().stream().map(tile).toList(), news.more()),
                news.lead() == null ? null : tile.apply(news.lead()),
                section(frame, SourceKind.DECISION_POINT, news.decisionPoints().stream().map(tile).toList(),
                        news.more()),
                new SectionView(ACTIVITIES, t.text("home.activities"), news.activities().stream().map(tile).toList(),
                        Stream.of(SourceKind.MISSION, SourceKind.REPORT, SourceKind.DEBRIEF)
                                .flatMap(kind -> more(frame, kind, news.more())).toList()),
                news.briefings() ? frame.categoryUrl(SourceKind.BRIEFING.area()) : null);
    }

    /** The area of the main page with the articles of one kind. */
    private static SectionView section(final CenFrame frame, final SourceKind kind, final List<TeaserView> teasers,
                                       final Set<SourceKind> more) {
        return new SectionView(kind.area(), frame.t().text(CenFrames.SECTION + kind.area()), teasers,
                more(frame, kind, more).toList());
    }

    /** The link to the category page of the kind, if it has articles that are not on the main page. */
    private static Stream<SectionView.More> more(final CenFrame frame, final SourceKind kind,
                                                 final Set<SourceKind> more) {
        return more.contains(kind) ? Stream.of(new SectionView.More(frame.t().text("more." + kind.area()),
                frame.categoryUrl(kind.area()))) : Stream.empty();
    }

    /**
     * The tiles or the list of a category. The framings of all title images come from one query.
     *
     * @param frame  the page frame.
     * @param kind   the kind of the category.
     * @param layout the shown view.
     * @param found  the articles of the page.
     * @param size   the page size of the request, or {@code null}; the switch between the views keeps it.
     * @param pager  the pager.
     * @return the model of the category page.
     */
    public CategoryPage category(final CenFrame frame, final SourceKind kind, final CategoryLayout layout,
                                 final CategoryView found, final String size, final ListPager pager) {
        Function<ArticleTeaser, TeaserView> tile = tiles(frame, found.articles().stream());
        return new CategoryPage(frame, layout, layouts(frame, kind, layout, size),
                found.articles().stream().map(tile).toList(), pager, null);
    }

    /**
     * @param frame    the page frame.
     * @param kind     the kind of the category.
     * @param size     the page size of the request, or {@code null}; the switch between the views keeps it.
     * @param calendar the calendar.
     * @return the model of the category page with the calendar.
     */
    public CategoryPage category(final CenFrame frame, final SourceKind kind, final String size,
                                 final CalendarView calendar) {
        return new CategoryPage(frame, CategoryLayout.CALENDAR, layouts(frame, kind, CategoryLayout.CALENDAR, size),
                List.of(), null, calendar);
    }

    private static List<CategoryPage.ViewLink> layouts(final CenFrame frame, final SourceKind kind,
                                                       final CategoryLayout shown, final String size) {
        return Arrays.stream(CategoryLayout.values()).map(layout -> new CategoryPage.ViewLink(
                frame.t().text("view." + layout.value()), layout.icon(), layoutUrl(frame, kind, layout, size),
                layout == shown)).toList();
    }

    /**
     * @param frame  the page frame.
     * @param kind   the kind of the category.
     * @param layout a view.
     * @param size   the page size, or {@code null} for none in the address.
     * @return the category page in the view.
     */
    static String layoutUrl(final CenFrame frame, final SourceKind kind, final CategoryLayout layout,
                            final String size) {
        return frame.categoryUrl(kind.area()) + "&" + CategoryController.VIEW + "=" + layout.value()
                + (size == null ? "" : "&" + PageSize.PARAMETER + "=" + size);
    }

    /**
     * @param frame   the page frame.
     * @param article the article.
     * @return the model of the detail page without a link to the editing page, for the preview.
     */
    public ArticlePage article(final CenFrame frame, final ArticleDetailView article) {
        return article(frame, article, (String) null);
    }

    /**
     * @param frame   the page frame.
     * @param article the released article.
     * @param caller  the reader with the editor roles of the login. The faction of the article decides, not the one of the
     *                page: they differ for the default article of a decision point.
     * @return the model of the detail page.
     */
    public ArticlePage article(final CenFrame frame, final ArticleDetailView article, final EditorCaller caller) {
        return article(frame, article, caller.mayEdit(article.articleFaction())
                ? frame.ctx() + "/editor/articles/" + article.articleId() + "?language=" + article.language() : null);
    }

    private ArticlePage article(final CenFrame frame, final ArticleDetailView article, final String editHref) {
        MessageLocalizer t = frame.t();
        Locale reader = t.locale();
        String notice = article.fallbackLanguage()
                ? t.text("article.language-unavailable", reader.getDisplayLanguage(reader),
                        Locale.forLanguageTag(article.language()).getDisplayLanguage(reader))
                : null;
        String ctx = frame.ctx();
        return new ArticlePage(frame, new NewsArticleView(article.title(), kind(t, article.kind()), article.language(),
                notice,
                image(ctx, titleImage(article.titleImage(), images::findDetails), article.titleImageAlt()),
                html(article.teaser(), CenArticleImageResolver.IMAGES, article.images(), ctx),
                html(article.text(), CenArticleImageResolver.IMAGES, article.images(), ctx),
                CoreEarthDates.label(time, article.ced()), CoreEarthDates.iso(article.ced()),
                date(article.released()), iso(article.released()),
                frame.homeUrl(), editHref,
                aiLabel(frame, article.aiLabel()),
                article.authors().isEmpty() ? null : t.text("article.authors", String.join(", ", article.authors()))));
    }

    /**
     * @param frame  the page frame; its faction is the faction of the detail page.
     * @param teaser the teaser.
     * @return the teaser for the template.
     */
    public TeaserView teaser(final CenFrame frame, final ArticleTeaser teaser) {
        return teaser(frame, teaser, images::findDetails);
    }

    private TeaserView teaser(final CenFrame frame, final ArticleTeaser teaser,
                              final Function<UUID, Optional<Image>> stored) {
        MessageLocalizer t = frame.t();
        String ctx = frame.ctx();
        String other = teaser.fallbackLanguage()
                ? t.text("teaser.other-language",
                        Locale.forLanguageTag(teaser.language()).getDisplayLanguage(t.locale()))
                : null;
        Image image = titleImage(teaser.titleImage(), stored);
        // The title image is known to be stored, so the rendering of the text needs no query for it.
        List<UUID> known = image == null ? List.of() : List.of(image.getId());
        return new TeaserView(href(frame, teaser), kind(t, teaser.kind()), teaser.language(), other,
                teaser.title(),
                html(teaser.teaser(), CenArticleImageResolver.STORED_IMAGES, known, ctx),
                image(ctx, image, teaser.titleImageAlt()), CoreEarthDates.label(time, teaser.ced()),
                CoreEarthDates.iso(teaser.ced()), date(teaser.released()), iso(teaser.released()),
                aiLabel(frame, teaser.aiLabel()));
    }

    private static NewsArticleView.AiLabel aiLabel(final CenFrame frame, final boolean shown) {
        return shown ? new NewsArticleView.AiLabel(frame.ctx() + AI_ICON, frame.t().text("article.ai-label")) : null;
    }

    /**
     * @param frame  the page frame.
     * @param teaser an article.
     * @return the entry of the article in the calendar.
     */
    static CalendarView.Entry entry(final CenFrame frame, final ArticleTeaser teaser) {
        return new CalendarView.Entry(teaser.title(), teaser.language(), href(frame, teaser));
    }

    private static String href(final CenFrame frame, final ArticleTeaser teaser) {
        return frame.ctx() + "/news/" + teaser.articleId() + "?" + CenFrames.FACTION + "=" + frame.faction();
    }

    /**
     * @param markdown  the Markdown.
     * @param attribute the context attribute of {@link CenArticleImageResolver} that names the images.
     * @param images    the images that the text may show.
     * @param ctx       the context path.
     * @return the sanitised HTML.
     */
    private String html(final String markdown, final String attribute, final Collection<UUID> images,
                        final String ctx) {
        return renderer.render(markdown, new ArticleRenderContext(ctx,
                Map.of(attribute, CenArticleImageResolver.allowed(images))));
    }

    private static String kind(final MessageLocalizer t, final SourceKind kind) {
        return t.text("kind." + kind.area());
    }

    /** The tile of each of the articles; the sizes and the framings of all title images come from one query. */
    private Function<ArticleTeaser, TeaserView> tiles(final CenFrame frame, final Stream<ArticleTeaser> articles) {
        Set<UUID> ids = articles.map(ArticleTeaser::titleImage).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, Image> stored = images.findAllDetails(ids).stream()
                .collect(Collectors.toMap(Image::getId, Function.identity()));
        return article -> teaser(frame, article, id -> Optional.ofNullable(stored.get(id)));
    }

    /** The title image; {@code null} without one and for an image that is not stored any more. */
    private static Image titleImage(final UUID image, final Function<UUID, Optional<Image>> stored) {
        return Optional.ofNullable(image).flatMap(stored).orElse(null);
    }

    private static TitleImageView image(final String ctx, final Image image, final String alt) {
        return image == null ? null : new TitleImageView(ctx + ImageUrls.urlOf(image.getId()), alt,
                ImageRendition.of(image, TITLE_IMAGE_ASPECT));
    }

    private String date(final Instant value) {
        return value == null ? null : time.date(value);
    }

    private static String iso(final Instant value) {
        return value == null ? null : value.truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
