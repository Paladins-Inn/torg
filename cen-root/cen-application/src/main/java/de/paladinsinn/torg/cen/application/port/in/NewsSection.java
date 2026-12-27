/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.util.List;

/**
 * A column section of the main page: the released articles of one kind, the latest release first (ADR-065).
 *
 * @param kind     the kind of the source objects.
 * @param articles the teasers.
 */
public record NewsSection(SourceKind kind, List<ArticleTeaser> articles) {
    /**
     * Copies the teasers.
     */
    public NewsSection {
        articles = List.copyOf(articles);
    }
}
