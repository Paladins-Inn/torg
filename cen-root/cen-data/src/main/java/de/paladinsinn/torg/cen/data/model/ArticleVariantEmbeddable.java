/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A language variant of an article (table {@code cen_article_variant}, ADR-065).
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ArticleVariantEmbeddable {
    @Column(name = "title", length = 200, nullable = false)
    private String title;

    @Column(name = "teaser", length = 2000, nullable = false)
    private String teaser;

    @Column(name = "text", length = 50000, nullable = false)
    private String text;

    @Column(name = "title_image_alt", length = 250, nullable = false)
    private String titleImageAlt;

    /** Whether an editor took the output of an AI service into the variant (ADR-071). */
    @Column(name = "ai_assisted", nullable = false)
    private boolean aiAssisted;
}
