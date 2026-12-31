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
 * page and its images. It carries nothing about the editors and no notice. A later field, such as the authors, is added
 * as a new component; receivers ignore the fields that they do not know (ADR-003).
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
 */
public record ArticleData(UUID id, int version, String faction, SourceKind kind, UUID source, LocalDate ced,
                          OffsetDateTime happened, OffsetDateTime released, String url, UUID titleImage,
                          List<ImageData> images, List<VariantData> variants) {
    /**
     * Copies the lists.
     */
    public ArticleData {
        images = List.copyOf(images);
        variants = List.copyOf(variants);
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
     */
    public record VariantData(String language, String title, String teaser, String text, String titleImageAlt,
                              String url) {
    }
}
