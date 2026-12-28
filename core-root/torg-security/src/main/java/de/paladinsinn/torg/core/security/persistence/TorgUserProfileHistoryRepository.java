/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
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

    /**
     * @param profileId the id of the profile.
     * @param visible   the visibilities to read; not empty.
     * @param pageable  the page and its order.
     * @return a page of the events of the profile with one of the visibilities.
     */
    Page<TorgUserProfileHistoryEntity> findByProfileIdAndVisibilityIn(UUID profileId,
                                                                      Collection<HistoryVisibility> visible,
                                                                      Pageable pageable);

    /**
     * @param profileId  the id of the profile.
     * @param visibility the visibility.
     * @param creator    the creator.
     * @param pageable   the page and its order.
     * @return a page of the events of the profile with the visibility, created by the creator.
     */
    Page<TorgUserProfileHistoryEntity> findByProfileIdAndVisibilityAndCreatorProfileId(UUID profileId,
                                                                                       HistoryVisibility visibility,
                                                                                       UUID creator,
                                                                                       Pageable pageable);

    /**
     * @param profileId the id of the profile.
     * @param visible   the visibilities to read; not empty.
     * @param creator   the profile whose {@code private} events are read as well.
     * @param pageable  the page and its order.
     * @return a page of the events of the profile with one of the visibilities or {@code private} and created by the
     *         creator (ADR-053).
     */
    @Query("select h from TorgUserProfileHistoryEntity h where h.profileId = :profileId and (h.visibility in :visible"
            + " or (h.visibility = de.paladinsinn.torg.core.security.domain.HistoryVisibility.PRIVATE"
            + " and h.creatorProfileId = :creator))")
    Page<TorgUserProfileHistoryEntity> findVisibleOrCreatedBy(@Param("profileId") UUID profileId,
                                                              @Param("visible") Collection<HistoryVisibility> visible,
                                                              @Param("creator") UUID creator, Pageable pageable);

    /**
     * Locks profiles against their deletion until the end of the transaction, in the order of their ids.
     *
     * @param ids the ids of profiles; not empty.
     * @return the ids of the profiles that exist.
     */
    @Query(value = "SELECT p.id FROM torg_user_profile p WHERE p.id IN (:ids) ORDER BY p.id FOR KEY SHARE",
            nativeQuery = true)
    List<UUID> lockProfiles(@Param("ids") Collection<UUID> ids);
}
