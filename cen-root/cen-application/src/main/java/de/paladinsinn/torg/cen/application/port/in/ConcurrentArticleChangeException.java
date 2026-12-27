/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.UUID;

/**
 * The article changed since the editor read it, for example by another editor or by a source change (ADR-065).
 */
public class ConcurrentArticleChangeException extends RuntimeException {
    /**
     * @param article the id of the article.
     */
    public ConcurrentArticleChangeException(final UUID article) {
        super("Article changed concurrently: " + article);
    }
}
