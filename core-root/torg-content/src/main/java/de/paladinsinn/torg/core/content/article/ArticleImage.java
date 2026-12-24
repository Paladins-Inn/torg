/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import java.util.Objects;
import java.util.UUID;

/**
 * The image that an {@link ArticleImageResolver} found for a reference: an image of the shared image function
 * (ADR-042).
 *
 * @param id  the id of the image; never {@code null}.
 * @param alt the stored alternative text of the image; used when the article gives none; may be {@code null}.
 */
public record ArticleImage(UUID id, String alt) {
    /**
     * @param id  the id of the image.
     * @param alt the stored alternative text, may be {@code null}.
     */
    public ArticleImage {
        Objects.requireNonNull(id, "id");
    }
}
