/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.ArticleVariant;

import java.util.List;

/**
 * Driven port: the links that readers get in a language variant (ADR-065). Only the rendering knows them, because the
 * Markdown can write one address in many ways.
 */
@FunctionalInterface
public interface ArticleLinks {
    /**
     * @param variant the language variant.
     * @return the addresses of the links in the rendered teaser and text.
     */
    List<String> addresses(ArticleVariant variant);
}
