/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.valid;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import lombok.RequiredArgsConstructor;

/** Valid: an inbound adapter reading the three public reference-data areas unrestricted. */
@RequiredArgsConstructor
public class PublicReferenceReader {

    private final CatalogQuery<Article> articles;
    private final CatalogQuery<Publication> publications;
    private final CatalogQuery<Tag> tags;

    public int total() {
        return articles.findAll().size() + publications.findAll().size() + tags.findAll().size();
    }
}
