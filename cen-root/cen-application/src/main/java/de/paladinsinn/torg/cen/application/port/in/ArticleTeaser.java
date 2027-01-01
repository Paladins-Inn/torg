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
import java.util.UUID;

/**
 * The teaser of a released article on the main page and the category pages (ADR-065). The teaser
 * is Markdown; the page renders it through the sanitising Markdown pipeline of {@code torg-content} before it reaches a
 * template.
 *
 * @param articleId        the id of the article.
 * @param faction          the faction of the article; {@code delphi-council} for the default article of a decision
 *                         point on the page of another faction.
 * @param kind             the kind of the source object.
 * @param language         the language of the shown variant; the {@code lang} attribute of the teaser.
 * @param fallbackLanguage {@code true} if the variant is not in the language of the reader.
 * @param title            the title.
 * @param teaser           the teaser (Markdown).
 * @param titleImage       the title image of the shared image function, or {@code null}.
 * @param titleImageAlt    the alternative text of the title image in the language of the variant; empty if decorative.
 * @param ced              the Core Earth Date (CED) of the happening, or {@code null}; it dates the article in the calendar.
 * @param happened         the real time of the happening, or {@code null}.
 * @param released         the time of the release.
 * @param aiLabel          whether the teaser shows the AI label: the variant holds AI output, and no editor hid the
 *                         label (ADR-071).
 */
public record ArticleTeaser(UUID articleId, String faction, SourceKind kind, String language,
                            boolean fallbackLanguage, String title, String teaser, UUID titleImage,
                            String titleImageAlt, LocalDate ced, Instant happened, Instant released,
                            boolean aiLabel) {
    /**
     * A teaser without the AI label, with the other components like the record.
     */
    public ArticleTeaser(final UUID articleId, final String faction, final SourceKind kind, final String language,
                         final boolean fallbackLanguage, final String title, final String teaser,
                         final UUID titleImage, final String titleImageAlt, final LocalDate ced,
                         final Instant happened, final Instant released) {
        this(articleId, faction, kind, language, fallbackLanguage, title, teaser, titleImage, titleImageAlt, ced,
                happened, released, false);
    }

    /**
     * Builds the teaser of an article; the main page and the preview of the editor share it.
     *
     * @param article  the article.
     * @param resolved the variant for the reader.
     * @param source   the source object of the article, or {@code null}.
     * @return the teaser.
     */
    public static ArticleTeaser of(final Article article, final Article.ResolvedVariant resolved,
                                   final SourceObject source) {
        ArticleVariant variant = resolved.variant();
        return new ArticleTeaser(article.id(), article.faction(), article.source().kind(), variant.language(),
                resolved.fallback(), variant.title(), variant.teaser(), article.titleImage(), variant.titleImageAlt(),
                source == null ? null : source.ced(), source == null ? null : source.happened(), article.released(),
                article.showsAiLabel(variant.language()));
    }
}
