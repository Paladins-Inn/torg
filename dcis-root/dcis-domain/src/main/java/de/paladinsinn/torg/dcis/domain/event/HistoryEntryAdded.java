/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.util.Objects;
import java.util.UUID;

/**
 * A user added a manual entry to the history of a data object (ADR-053). The entry is written already, so this event
 * carries no history of its own.
 *
 * @param ownerType the type of the data object.
 * @param ownerId   the id of the data object.
 * @param actor     the user profile of the user.
 */
public record HistoryEntryAdded(HistoryOwnerType ownerType, UUID ownerId, UUID actor) implements DcisEvent {
    /**
     * Checks the event.
     */
    public HistoryEntryAdded {
        Objects.requireNonNull(ownerType, "ownerType");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(actor, "actor");
    }
}
