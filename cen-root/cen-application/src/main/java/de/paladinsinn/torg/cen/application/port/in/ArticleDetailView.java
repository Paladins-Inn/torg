/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleAuthor;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The detail page of a released article (ADR-065). Teaser and text are Markdown; the page renders them through the
 * sanitising Markdown pipeline of {@code torg-content}, which resolves {@code image:<uuid>}.
 *
 * @param articleId        the id of the article.
 * @param faction          the faction of the page.
 * @param articleFaction   the faction of the article; differs from {@code faction} for the default article of a
 *                         decision point.
 * @param kind             the kind of the source object.
 * @param language         the language of the shown variant; the {@code lang} attribute of the article.
 * @param fallbackLanguage {@code true} if the variant is not in the language of the reader; the page shows a notice.
 * @param languages        the languages of all variants, sorted.
 * @param title            the title.
 * @param teaser           the teaser (Markdown).
 * @param text             the article text (Markdown).
 * @param titleImage       the title image, or {@code null}.
 * @param titleImageAlt    the alternative text of the title image in the language of the variant; empty if decorative.
 * @param images           the attached images.
 * @param ced              the Core Earth Date (CED) of the happening, or {@code null}.
 * @param happened         the real time of the happening, or {@code null}.
 * @param released         the time of the release.
 * @param aiLabel          whether the page shows the AI label: the variant holds AI output, and no editor hid the label
 *                         (ADR-071).
 * @param authors          the display names of the authors, in the order of their first change (ADR-071).
 */
public record ArticleDetailView(UUID articleId, String faction, String articleFaction, SourceKind kind,
                                String language, boolean fallbackLanguage, List<String> languages, String title,
                                String teaser, String text, UUID titleImage, String titleImageAlt,
                                List<UUID> images, LocalDate ced, Instant happened, Instant released,
                                boolean aiLabel, List<String> authors) {
    /**
     * Copies the lists.
     */
    public ArticleDetailView {
        languages = List.copyOf(languages);
        images = List.copyOf(images);
        authors = authors == null ? List.of() : List.copyOf(authors);
    }

    /**
     * A detail view without the AI label and without authors.
     *
     * @param articleId        the id of the article.
     * @param faction          the faction of the page.
     * @param articleFaction   the faction of the article.
     * @param kind             the kind of the source object.
     * @param language         the language of the shown variant.
     * @param fallbackLanguage whether the variant is not in the language of the reader.
     * @param languages        the languages of all variants.
     * @param title            the title.
     * @param teaser           the teaser.
     * @param text             the text.
     * @param titleImage       the title image, or {@code null}.
     * @param titleImageAlt    the alternative text of the title image.
     * @param images           the attached images.
     * @param ced              the Core Earth Date, or {@code null}.
     * @param happened         the real time of the happening, or {@code null}.
     * @param released         the time of the release.
     */
    public ArticleDetailView(final UUID articleId, final String faction, final String articleFaction,
                             final SourceKind kind, final String language, final boolean fallbackLanguage,
                             final List<String> languages, final String title, final String teaser, final String text,
                             final UUID titleImage, final String titleImageAlt, final List<UUID> images,
                             final LocalDate ced, final Instant happened, final Instant released) {
        this(articleId, faction, articleFaction, kind, language, fallbackLanguage, languages, title, teaser, text,
                titleImage, titleImageAlt, images, ced, happened, released, false, List.of());
    }

    /**
     * Builds the detail view of an article; the detail page and the preview of the editor share it.
     *
     * @param article  the article.
     * @param faction  the faction of the page.
     * @param resolved the variant for the reader.
     * @param source   the source object of the article, or {@code null}.
     * @return the detail view.
     */
    public static ArticleDetailView of(final Article article, final String faction,
                                       final Article.ResolvedVariant resolved, final SourceObject source) {
        ArticleVariant variant = resolved.variant();
        return new ArticleDetailView(article.id(), faction, article.faction(), article.source().kind(),
                variant.language(), resolved.fallback(),
                article.completeVariants().stream().map(ArticleVariant::language).toList(), variant.title(),
                variant.teaser(), variant.text(), article.titleImage(), variant.titleImageAlt(), article.images(),
                source == null ? null : source.ced(), source == null ? null : source.happened(), article.released(),
                !article.aiLabelHidden() && variant.aiAssisted(),
                article.authors().stream().map(ArticleAuthor::name).toList());
    }
}
