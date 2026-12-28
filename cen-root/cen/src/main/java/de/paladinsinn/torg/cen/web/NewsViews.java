/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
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
    /** The seconds of one pass of the ticker per entry. */
    static final int TICKER_SECONDS_PER_ENTRY = 6;
    /** The shortest pass of the ticker in seconds. */
    static final int TICKER_MIN_SECONDS = 20;
    /** The aspect ratio of the title images on every page. */
    static final double TITLE_IMAGE_ASPECT = 16.0 / 9;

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
        Map<UUID, Image> stored = titleImages(news);
        Function<ArticleTeaser, TeaserView> tile = teaser -> teaser(frame, teaser,
                id -> Optional.ofNullable(stored.get(id)));
        List<TeaserView> points = news.decisionPoints().stream().map(tile).toList();
        TeaserView lead = news.lead() == null ? null : tile.apply(news.lead());
        List<SectionView> sections = news.sections().stream()
                .map(section -> new SectionView(section.kind().area(), t.text("section." + section.kind().area()),
                        section.articles().stream().map(tile).toList()))
                .toList();
        return new HomePage(frame, t.text("home.title", t.label(CenFrames.FACTION, news.faction())), ticker, seconds,
                points, lead, sections);
    }

    /**
     * @param frame   the page frame.
     * @param article the released article.
     * @return the model of the detail page.
     */
    public ArticlePage article(final CenFrame frame, final ArticleDetailView article) {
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
                date(article.released()), iso(article.released()),
                frame.homeUrl()));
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
        return new TeaserView(ctx + "/news/" + teaser.articleId() + "?" + CenFrames.FACTION + "=" + frame.faction(),
                kind(t, teaser.kind()), teaser.language(), other, teaser.title(),
                html(teaser.teaser(), CenArticleImageResolver.STORED_IMAGES, known, ctx),
                image(ctx, image, teaser.titleImageAlt()), date(teaser.released()), iso(teaser.released()));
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

    /** The size and the framing of the title images of the lead article, the row, and the sections, in one query. */
    private Map<UUID, Image> titleImages(final MainPageView news) {
        Set<UUID> ids = Stream.of(Stream.ofNullable(news.lead()), news.decisionPoints().stream(),
                        news.sections().stream().flatMap(section -> section.articles().stream()))
                .flatMap(Function.identity()).map(ArticleTeaser::titleImage).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return images.findAllDetails(ids).stream().collect(Collectors.toMap(Image::getId, Function.identity()));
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
