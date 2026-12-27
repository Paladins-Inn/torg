/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.Debrief;

import java.util.Objects;

/**
 * A change of a debrief (ADR-003, ADR-053): the full state after the change and the history entries of the use case.
 *
 * @param change  the kind of change.
 * @param debrief the a debrief after the change.
 * @param history the history entries of the use case.
 * @author klenkes74
 * @since 4.1.0
 */
public record DebriefEvent(DcisChange change, Debrief debrief, EventHistory history) implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change  the kind of change.
     * @param debrief the a debrief after the change.
     * @param history the history entries.
     */
    public DebriefEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(debrief, "debrief");
        Objects.requireNonNull(history, "history");
    }
}
