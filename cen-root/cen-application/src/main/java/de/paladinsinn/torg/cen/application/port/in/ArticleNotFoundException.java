/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.UUID;

/**
 * The article does not exist, or it belongs to a faction that the editor does not edit (ADR-065).
 */
public class ArticleNotFoundException extends RuntimeException {
    /**
     * @param article the id of the article.
     */
    public ArticleNotFoundException(final UUID article) {
        super("Article not found: " + article);
    }
}
