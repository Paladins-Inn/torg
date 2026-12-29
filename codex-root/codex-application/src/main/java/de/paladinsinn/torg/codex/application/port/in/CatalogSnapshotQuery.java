/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.access.PublicCosm;
import de.paladinsinn.torg.codex.domain.access.PublicFaction;
import de.paladinsinn.torg.codex.domain.model.Faction;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: the public state of the factions and the cosms for other systems (ADR-003, ADR-019). It answers without
 * regard to the caller, so it returns only what an anonymous reader sees.
 */
public interface CatalogSnapshotQuery {
    /**
     * The public state of an entry with its revision.
     *
     * @param state    the public state
     * @param revision the editorial revision, which grows with every change
     * @param <T>      the type of the state
     */
    record Snapshot<T>(T state, long revision) {
    }

    /**
     * Reads a faction.
     *
     * @param id the id of the faction
     * @return its public state; empty for an unknown, deleted, or unassigned faction
     */
    Optional<Snapshot<PublicFaction>> findFaction(UUID id);

    /**
     * Reads a cosm.
     *
     * @param id the id of the cosm
     * @return its public state; empty for an unknown or unassigned cosm
     */
    Optional<Snapshot<PublicCosm>> findCosm(UUID id);

    /**
     * Reduces the last state of a deleted faction, which no query finds any more.
     *
     * @param faction the last state
     * @return its public state; empty for an unassigned faction
     */
    Optional<PublicFaction> lastStateOf(Faction faction);

    /**
     * Lists the ids of all factions, also of those that a reader sees only as a teaser.
     *
     * @return the ids, sorted by the name of the faction
     */
    List<UUID> factionIds();

    /**
     * Lists the ids of all cosms.
     *
     * @return the ids, sorted by the name of the cosm
     */
    List<UUID> cosmIds();
}
