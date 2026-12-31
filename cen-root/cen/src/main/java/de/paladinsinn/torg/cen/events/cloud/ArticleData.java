/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The data of the events {@code cen.article.released} and {@code cen.article.updated} (event catalogue): a released
 * article as a reader sees it, with the full texts of its complete language variants and the absolute addresses of its
 * page and its images, the AI flag of each variant, the switch of the AI label, and the names of the authors (ADR-071).
 * It carries no profile id of an editor and no notice. A later field is added as a new component; receivers ignore the
 * fields that they do not know (ADR-003).
 *
 * @param id         the id of the article; also {@code ce-subject}.
 * @param version    the version of the article; it grows with every stored change.
 * @param faction    the slug of the faction of the article.
 * @param kind       the kind of the source object.
 * @param source     the DCIS id of the source object.
 * @param ced        the Core Earth Date of the happening, or {@code null}.
 * @param happened   the real time of the happening, or {@code null}.
 * @param released   the time of the release.
 * @param url        the absolute address of the detail page.
 * @param titleImage the id of the title image, one of {@code images}, or {@code null}.
 * @param images     the attached images, in their order.
 * @param variants   the complete language variants, sorted by language code.
 * @param aiLabelHidden whether an editor turned the AI label off; a copy then shows no label either (ADR-071).
 * @param authors    the display names of the authors, in the order of their first change (ADR-071).
 */
public record ArticleData(UUID id, int version, String faction, SourceKind kind, UUID source, LocalDate ced,
                          OffsetDateTime happened, OffsetDateTime released, String url, UUID titleImage,
                          List<ImageData> images, List<VariantData> variants, boolean aiLabelHidden,
                          List<String> authors) {
    /**
     * Copies the lists.
     */
    public ArticleData {
        images = List.copyOf(images);
        variants = List.copyOf(variants);
        authors = authors == null ? List.of() : List.copyOf(authors);
    }

    /**
     * The data of an article without authors and with the AI label shown.
     *
     * @param id         the id of the article.
     * @param version    the version of the article.
     * @param faction    the slug of the faction.
     * @param kind       the kind of the source object.
     * @param source     the DCIS id of the source object.
     * @param ced        the Core Earth Date, or {@code null}.
     * @param happened   the real time of the happening, or {@code null}.
     * @param released   the time of the release.
     * @param url        the absolute address of the detail page.
     * @param titleImage the id of the title image, or {@code null}.
     * @param images     the attached images.
     * @param variants   the complete language variants.
     */
    public ArticleData(final UUID id, final int version, final String faction, final SourceKind kind,
                       final UUID source, final LocalDate ced, final OffsetDateTime happened,
                       final OffsetDateTime released, final String url, final UUID titleImage,
                       final List<ImageData> images, final List<VariantData> variants) {
        this(id, version, faction, kind, source, ced, happened, released, url, titleImage, images, variants, false,
                List.of());
    }

    /**
     * An image of the article. A text references it as {@code image:} followed by its id.
     *
     * @param id  the id of the image.
     * @param url the absolute address of the image.
     */
    public record ImageData(UUID id, String url) {
    }

    /**
     * A complete language variant.
     *
     * @param language      the language code.
     * @param title         the title.
     * @param teaser        the teaser as Markdown source.
     * @param text          the full text as Markdown source.
     * @param titleImageAlt the alternative text of the title image in this language; empty for a decorative image.
     * @param url           the absolute address of the detail page in this language.
     * @param aiAssisted    whether the variant holds text written with the help of AI (ADR-071).
     */
    public record VariantData(String language, String title, String teaser, String text, String titleImageAlt,
                              String url, boolean aiAssisted) {
        /**
         * A variant without AI output.
         *
         * @param language      the language code.
         * @param title         the title.
         * @param teaser        the teaser.
         * @param text          the text.
         * @param titleImageAlt the alternative text of the title image.
         * @param url           the absolute address of the detail page in this language.
         */
        public VariantData(final String language, final String title, final String teaser, final String text,
                           final String titleImageAlt, final String url) {
            this(language, title, teaser, text, titleImageAlt, url, false);
        }
    }
}
