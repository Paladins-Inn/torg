/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Objects;
import java.util.UUID;

/**
 * A change of an operative (ADR-003, ADR-053): the full state after the change and the history of the use case. An
 * assignment to another owner also carries the owners; the history recorder derives its entries from them. The history
 * and the change of the owner never leave the DCIS: the published event carries the operative alone.
 *
 * @param change      the kind of change.
 * @param operative   the operative after the change.
 * @param history     the history of the use case: the acting user, the text of the user, and the entries.
 * @param ownerChange the owners before and after an assignment (ADR-041); {@code null} for every other change.
 * @author klenkes74
 * @since 4.1.0
 */
public record OperativeEvent(DcisChange change, Operative operative, EventHistory history, OwnerChange ownerChange)
        implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change      the kind of change.
     * @param operative   the operative after the change.
     * @param history     the history of the use case.
     * @param ownerChange the owners before and after an assignment.
     */
    public OperativeEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(operative, "operative");
        Objects.requireNonNull(history, "history");
    }

    /**
     * A change that keeps the owner.
     *
     * @param change    the kind of change.
     * @param operative the operative after the change.
     * @param history   the history of the use case.
     */
    // Explicit constructor: it is a record overload that fills the omitted component.
    public OperativeEvent(final DcisChange change, final Operative operative, final EventHistory history) {
        this(change, operative, history, null);
    }

    /**
     * The change of the owner of an operative, by the ids of the user profiles and never by a name.
     *
     * @param former the user profile of the former owner; {@code null} if nobody owned the operative.
     * @param owner  the user profile of the new owner.
     */
    public record OwnerChange(UUID former, UUID owner) {
        /**
         * Validates the change.
         *
         * @param former the user profile of the former owner.
         * @param owner  the user profile of the new owner.
         */
        public OwnerChange {
            Objects.requireNonNull(owner, "owner");
        }
    }
}
