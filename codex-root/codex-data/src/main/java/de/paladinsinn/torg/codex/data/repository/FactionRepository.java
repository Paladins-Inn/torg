/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.Faction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** The factions that are not deleted. */
public interface FactionRepository extends JpaRepository<Faction, UUID> {

    /**
     * Finds the factions of a cosm.
     *
     * @param cosm the slug of the cosm
     * @return the factions of the cosm
     */
    List<Faction> findByCosm(String cosm);
}
