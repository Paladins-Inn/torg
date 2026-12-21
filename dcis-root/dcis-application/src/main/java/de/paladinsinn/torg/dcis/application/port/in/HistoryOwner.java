/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Objects;
import java.util.UUID;

/**
 * The data object a history belongs to (ADR-053).
 *
 * @param type       the kind of the data object.
 * @param id         the id of the data object.
 * @param controller the user who controls the data object (for an operative: its namespace); may see its private
 *                   entries. {@code null} if nobody controls it.
 */
public record HistoryOwner(HistoryOwnerType type, UUID id, String controller) {
    /**
     * Validates the owner.
     *
     * @param type       the kind of the data object.
     * @param id         the id of the data object.
     * @param controller the user who controls the data object.
     */
    public HistoryOwner {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");
    }

    /**
     * @param operative the operative.
     * @return the operative as owner of its history; the player of its namespace controls it.
     */
    public static HistoryOwner of(final Operative operative) {
        return new HistoryOwner(HistoryOwnerType.OPERATIVE, operative.getId(), operative.getNameSpace());
    }

    /**
     * Nobody controls a faction: only {@code ORGA} and {@code ADMIN} change factions, and they read every entry anyway
     * (ADR-053). The faction stores no creator, so a controller could not be derived on later reads either.
     *
     * @param faction the faction.
     * @return the faction as owner of its history; nobody controls it.
     */
    public static HistoryOwner of(final Faction faction) {
        return new HistoryOwner(HistoryOwnerType.FACTION, faction.getId(), null);
    }
}
