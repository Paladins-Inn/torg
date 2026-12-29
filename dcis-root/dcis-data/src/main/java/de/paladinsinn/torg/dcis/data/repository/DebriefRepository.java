/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Debrief;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the debriefs; the searches use {@link CampaignSpecifications}.
 */
public interface DebriefRepository extends JpaRepository<Debrief, UUID>, JpaSpecificationExecutor<Debrief> {
    /**
     * @param briefing the id of the briefing.
     * @return the debrief of the briefing, deleted ones included.
     */
    Optional<Debrief> findByBriefing(UUID briefing);

    /**
     * @param briefings the ids of the briefings.
     * @return the debriefs of the briefings, deleted ones included.
     */
    List<Debrief> findByBriefingIn(Collection<UUID> briefings);

    /** @return the debriefs that are not deleted, in the order of their ids. */
    List<Debrief> findAllByDeletedIsNullOrderById();
}
