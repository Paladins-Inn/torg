/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.Objects;
import java.util.UUID;

/**
 * The identifiers of an article that readers no longer see, for the events of a withdrawal and a deletion (ADR-065).
 *
 * @param id      the id of the article.
 * @param version the version of the article at the withdrawal or the deletion.
 * @param faction the slug of the faction of the article.
 * @param source  the kind and the DCIS id of the source object.
 */
public record ArticleKey(UUID id, int version, String faction, SourceRef source) {
    /**
     * Checks the mandatory parts.
     */
    public ArticleKey {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(faction, "faction");
        Objects.requireNonNull(source, "source");
    }

    /**
     * @param article the article.
     * @return its identifiers.
     */
    public static ArticleKey of(final Article article) {
        return new ArticleKey(article.id(), article.version(), article.faction(), article.source());
    }
}
