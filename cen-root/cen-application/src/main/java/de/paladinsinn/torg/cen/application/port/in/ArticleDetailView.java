/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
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
 */
public record ArticleDetailView(UUID articleId, String faction, String articleFaction, SourceKind kind,
                                String language, boolean fallbackLanguage, List<String> languages, String title,
                                String teaser, String text, UUID titleImage, String titleImageAlt,
                                List<UUID> images, LocalDate ced, Instant happened, Instant released) {
    /**
     * Copies the lists.
     */
    public ArticleDetailView {
        languages = List.copyOf(languages);
        images = List.copyOf(images);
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
                source == null ? null : source.ced(), source == null ? null : source.happened(), article.released());
    }
}
