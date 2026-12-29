/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Briefing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the briefings; the searches use {@link CampaignSpecifications}.
 */
public interface BriefingRepository extends JpaRepository<Briefing, UUID>, JpaSpecificationExecutor<Briefing> {

    /** @return the briefings that are not deleted, in the order of their ids. */
    List<Briefing> findAllByDeletedIsNullOrderById();
}
