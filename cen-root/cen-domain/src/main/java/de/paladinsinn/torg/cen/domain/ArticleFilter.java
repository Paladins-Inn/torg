/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Objects;

/**
 * The filter of the work list of the editors (ADR-065): the articles of one faction, on request only those of a state,
 * of a kind of source object, or with a notice.
 *
 * @param faction the slug of the faction.
 * @param state   the state, or {@code null} for all.
 * @param kind    the kind of the source object, or {@code null} for all.
 * @param notice  whether only articles with a notice about the source object count.
 */
public record ArticleFilter(String faction, ArticleState state, SourceKind kind, boolean notice) {
    /**
     * Checks the faction.
     */
    public ArticleFilter {
        Objects.requireNonNull(faction, "faction");
    }
}
