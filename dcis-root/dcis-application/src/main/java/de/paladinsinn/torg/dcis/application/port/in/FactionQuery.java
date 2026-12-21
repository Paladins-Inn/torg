/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Faction;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading factions (ADR-043). Reading is public; a deleted faction looks exactly like a missing one.
 */
public interface FactionQuery {
    /**
     * @param id the id of the faction.
     * @return the faction; empty if it does not exist or has been deleted.
     */
    Optional<Faction> findById(UUID id);

    /**
     * @param slug the slug of the faction.
     * @return the faction; empty if it does not exist or has been deleted.
     */
    Optional<Faction> findBySlug(String slug);

    /**
     * @param request the requested page.
     * @return a page of the factions that are not deleted, ordered by slug.
     */
    Page<Faction> list(PageRequest request);
}
