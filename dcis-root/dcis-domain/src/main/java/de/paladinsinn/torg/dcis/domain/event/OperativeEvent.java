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
 * and the change of the owner never leave the DCIS: the published event carries the operative alone. A change of the
 * consent to the naming in Core Earth News (ADR-041) always comes with its legal entry; its evidence follows the event.
 *
 * @param change      the kind of change.
 * @param operative   the operative after the change.
 * @param history     the history of the use case: the acting user, the text of the user, and the entries.
 * @param ownerChange the owners before and after an assignment (ADR-041); {@code null} for every other change.
 * @param newsConsent what happened to the consent to the naming in Core Earth News; {@code null} if it stays as it was.
 * @author klenkes74
 * @since 4.1.0
 */
public record OperativeEvent(DcisChange change, Operative operative, EventHistory history, OwnerChange ownerChange,
                             NewsConsentChange newsConsent)
        implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change      the kind of change.
     * @param operative   the operative after the change.
     * @param history     the history of the use case.
     * @param ownerChange the owners before and after an assignment.
     * @param newsConsent what happened to the consent to the naming in Core Earth News.
     */
    public OperativeEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(operative, "operative");
        Objects.requireNonNull(history, "history");
        if (newsConsent != null && history.entries().stream().noneMatch(EventHistoryEntry::legal)) {
            throw new IllegalArgumentException("A change of the consent needs its legal history entry.");
        }
    }

    /**
     * A change that keeps the consent to the naming in Core Earth News.
     *
     * @param change      the kind of change.
     * @param operative   the operative after the change.
     * @param history     the history of the use case.
     * @param ownerChange the owners before and after an assignment.
     */
    // Explicit constructor: it is a record overload that fills the omitted component.
    public OperativeEvent(final DcisChange change, final Operative operative, final EventHistory history,
                          final OwnerChange ownerChange) {
        this(change, operative, history, ownerChange, null);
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
        this(change, operative, history, null, null);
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
