/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Objects;

/**
 * A change of an operative (ADR-003, ADR-053): the full state after the change and the history entries of the use case.
 *
 * @param change  the kind of change.
 * @param operative the an operative after the change.
 * @param history the history entries of the use case.
 * @author klenkes74
 * @since 4.1.0
 */
public record OperativeEvent(DcisChange change, Operative operative, EventHistory history) implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change  the kind of change.
     * @param operative the an operative after the change.
     * @param history the history entries.
     */
    public OperativeEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(operative, "operative");
        Objects.requireNonNull(history, "history");
    }
}
