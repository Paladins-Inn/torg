/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A released article as a reader sees it, for the events to other systems (ADR-065): the complete language variants
 * with their full texts, the images, the faction, and the dates of the detail page. It holds no notice, no draft text,
 * no incomplete variant, and nothing about the editors. A later field, such as the authors, is added as a new
 * component; the events stay compatible because receivers ignore unknown fields (ADR-003).
 *
 * @param id         the id of the article.
 * @param version    the version of the article; it grows with every stored change.
 * @param faction    the slug of the faction of the article.
 * @param source     the kind and the DCIS id of the source object.
 * @param ced        the Core Earth Date (CED) of the happening, or {@code null}.
 * @param happened   the real time of the happening, or {@code null}.
 * @param released   the time of the release.
 * @param titleImage the title image, one of {@code images}, or {@code null}.
 * @param images     the attached images, in their order; the texts reference them by their ids.
 * @param variants   the complete language variants, sorted by language code.
 */
public record PublishedArticle(UUID id, int version, String faction, SourceRef source, LocalDate ced,
                               Instant happened, Instant released, UUID titleImage, List<UUID> images,
                               List<ArticleVariant> variants) {
    /**
     * Checks the mandatory parts and copies the lists.
     */
    public PublishedArticle {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(faction, "faction");
        Objects.requireNonNull(source, "source");
        images = List.copyOf(images);
        variants = List.copyOf(variants);
    }

    /**
     * @param article the article.
     * @param source  the copy of its source object, or {@code null} if CEN has none.
     * @return the article as a reader sees it.
     */
    public static PublishedArticle of(final Article article, final SourceObject source) {
        return new PublishedArticle(article.id(), article.version(), article.faction(), article.source(),
                source == null ? null : source.ced(), source == null ? null : source.happened(), article.released(),
                article.titleImage(), article.images(), article.completeVariants());
    }

    /**
     * @param other another state of the article.
     * @return {@code true} if a reader sees no difference; the version does not count.
     */
    public boolean sameContent(final PublishedArticle other) {
        return new PublishedArticle(id, other.version, faction, source, ced, happened, released, titleImage, images,
                variants).equals(other);
    }
}
