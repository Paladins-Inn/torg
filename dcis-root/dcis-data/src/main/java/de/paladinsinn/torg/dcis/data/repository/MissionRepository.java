/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Mission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the missions; the searches use {@link CampaignSpecifications}.
 */
public interface MissionRepository extends JpaRepository<Mission, UUID>, JpaSpecificationExecutor<Mission> {

    /**
     * @param url an image url.
     * @return {@code true} if a stored entry, deleted or not, uses the url as its image, in any case of the letters,
     *         so that an older spelling of an uploaded image counts as well (ADR-042).
     */
    boolean existsByImageUrlIgnoreCase(String url);

    /** @return the missions that are not deleted, in the order of their ids. */
    List<Mission> findAllByDeletedIsNullOrderById();
}
