/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Set;

/**
 * The scope of the computed assignment of a decision point (ADR-062): the time window, both limits included, and the
 * factions.
 *
 * @param from     the earliest start, included.
 * @param to       the target time, included.
 * @param factions the slugs of the factions; never empty.
 * @author klenkes74
 * @since 2.1.1
 */
public record DecisionPointScope(OffsetDateTime from, OffsetDateTime to, Set<String> factions) {
    /**
     * Validates the scope.
     *
     * @param from     the earliest start.
     * @param to       the target time.
     * @param factions the slugs of the factions.
     */
    public DecisionPointScope {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        factions = Set.copyOf(factions);
        if (factions.isEmpty()) {
            throw new IllegalArgumentException("A decision point spans at least one faction.");
        }
    }

    /**
     * @param point the decision point.
     * @return the scope of the decision point.
     */
    public static DecisionPointScope of(final DecisionPoint point) {
        return new DecisionPointScope(point.getEarliestStart(), point.getTarget(), point.getFactions());
    }
}
