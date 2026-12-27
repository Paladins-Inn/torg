/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;

import java.util.Objects;

/**
 * A change of a decision point (ADR-003, ADR-053): the full state after the change and the history entries of the use case.
 *
 * @param change  the kind of change.
 * @param point the a decision point after the change.
 * @param history the history entries of the use case.
 * @author klenkes74
 * @since 4.1.0
 */
public record DecisionPointEvent(DcisChange change, DecisionPoint point, EventHistory history) implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change  the kind of change.
     * @param point the a decision point after the change.
     * @param history the history entries.
     */
    public DecisionPointEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(point, "point");
        Objects.requireNonNull(history, "history");
    }
}
