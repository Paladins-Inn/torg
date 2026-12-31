/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import java.util.List;

/**
 * Service provider interface of the sitemap (ADR-069): every bean of this type adds pages to the sitemap of the
 * application. A source MUST list only pages that an anonymous reader may open, and it MUST NOT read the caller of the
 * request: the sitemap is the same for every visitor and is cached.
 */
@FunctionalInterface
public interface SitemapEntrySource {

    /**
     * @return the pages of this source, with paths relative to the context path.
     */
    List<SitemapEntry> entries();
}
