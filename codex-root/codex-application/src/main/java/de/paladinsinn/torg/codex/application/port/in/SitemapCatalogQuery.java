/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;

/**
 * Driving port of the sitemap of the reader (ADR-069). It knows no caller: its answer is what an anonymous reader may
 * open, whoever asks, so a crawler never learns of a gated, a teaser, or an unassigned entry (ADR-019).
 */
@FunctionalInterface
public interface SitemapCatalogQuery {

    /**
     * Lists the paths of the reader pages that an anonymous reader may open: the home page, every category page, the
     * entries of the product-bound areas that the free tier grants, all publications and tags, and the decks of the
     * free tier. A detail path uses the canonical slug of the entry.
     *
     * @return the paths below the context path, without duplicates
     */
    List<String> publicPaths();
}
