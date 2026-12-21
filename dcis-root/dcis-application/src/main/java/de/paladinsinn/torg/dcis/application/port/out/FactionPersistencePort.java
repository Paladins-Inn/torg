/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the factions (tenants, ADR-043).
 */
public interface FactionPersistencePort {
    /**
     * @param id the id of the faction.
     * @return the faction, deleted ones included, if it exists.
     */
    Optional<Faction> findById(UUID id);

    /**
     * @param slug the slug of the faction.
     * @return the faction, deleted ones included, if it exists.
     */
    Optional<Faction> findBySlug(String slug);

    /**
     * @return all factions that are not deleted, ordered by slug.
     */
    List<Faction> findAllActive();

    /**
     * @param request the requested page.
     * @return a page of the factions that are not deleted, ordered by slug.
     */
    Page<Faction> findAllActive(PageRequest request);

    /**
     * A slug is never reused, so a deleted faction keeps its slug taken.
     *
     * @param slug the slug.
     * @return {@code true} if a faction, deleted ones included, has the slug.
     */
    boolean slugExists(String slug);

    /**
     * @param slug the slug of the faction.
     * @return the number of operatives of the faction that are not retired.
     */
    long countActiveOperatives(String slug);

    /**
     * Stores the faction and its history entry in one transaction: both are stored, or neither (ADR-053).
     *
     * @param faction the faction to create or update.
     * @param entry   the history entry of the change.
     * @return the persisted faction.
     */
    Faction save(Faction faction, HistoryEntry entry);
}
