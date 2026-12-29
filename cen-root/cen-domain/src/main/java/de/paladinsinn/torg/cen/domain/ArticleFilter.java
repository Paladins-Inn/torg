/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * The filter of the work list of the editors (ADR-065): the articles of one faction, on request only those of some
 * states, of a kind of source object, or with a notice.
 *
 * @param faction the slug of the faction.
 * @param states  the states; {@code null} or empty for all.
 * @param kind    the kind of the source object, or {@code null} for all.
 * @param notice  whether only articles with a notice about the source object count.
 */
public record ArticleFilter(String faction, Set<ArticleState> states, SourceKind kind, boolean notice) {
    /**
     * Checks the faction and copies the states.
     */
    public ArticleFilter {
        Objects.requireNonNull(faction, "faction");
        states = states == null || states.isEmpty() ? Set.copyOf(EnumSet.allOf(ArticleState.class))
                : Set.copyOf(states);
    }
}
