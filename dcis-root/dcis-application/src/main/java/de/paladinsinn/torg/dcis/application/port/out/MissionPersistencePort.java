/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Mission;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the missions.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface MissionPersistencePort {
    /**
     * @param id the id of the mission.
     * @return the mission, deleted ones included, if it exists.
     */
    Optional<Mission> findById(UUID id);

    /**
     * @param ids the ids of the missions.
     * @return the missions with these ids, deleted ones included, in no particular order.
     */
    List<Mission> findByIds(Collection<UUID> ids);

    /**
     * @param faction       the faction (tenant) slug; always applied: only missions assigned to it.
     * @param filter        the search criteria.
     * @param publishedOnly {@code true} to return published missions only.
     * @param request       the requested page.
     * @return a page of the matching missions, the latest start first, then by name and id.
     */
    Page<Mission> search(String faction, MissionFilter filter, boolean publishedOnly, PageRequest request);

    /**
     * Stores the mission and its history entry in one transaction: both are stored, or neither (ADR-053).
     *
     * @param mission the mission to create or update.
     * @param entry   the history entry of the change.
     * @return the persisted mission.
     */
    Mission save(Mission mission, HistoryEntry entry);
}
