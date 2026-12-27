/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.FactionXp;

import java.util.Objects;

/**
 * A change of the XP account of a faction (ADR-003, ADR-053): the full state after the change and the history entries of the use case.
 *
 * @param change  the kind of change.
 * @param account the the XP account of a faction after the change.
 * @param history the history entries of the use case.
 * @author klenkes74
 * @since 4.1.0
 */
public record FactionXpEvent(DcisChange change, FactionXp account, EventHistory history) implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change  the kind of change.
     * @param account the the XP account of a faction after the change.
     * @param history the history entries.
     */
    public FactionXpEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(history, "history");
    }
}
