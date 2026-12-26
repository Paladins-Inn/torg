/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Spring Data repository of the history of the user profiles (ADR-064).
 */
public interface TorgUserProfileHistoryRepository extends JpaRepository<TorgUserProfileHistoryEntity, UUID> {
    /**
     * @param profileId the id of the profile.
     * @param pageable  the page and its order.
     * @return a page of the events of the profile.
     */
    Page<TorgUserProfileHistoryEntity> findByProfileId(UUID profileId, Pageable pageable);
}
