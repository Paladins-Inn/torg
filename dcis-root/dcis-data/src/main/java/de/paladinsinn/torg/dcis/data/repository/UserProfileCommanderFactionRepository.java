/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the commander factions of the user profiles (ADR-056).
 */
public interface UserProfileCommanderFactionRepository
        extends JpaRepository<UserProfileCommanderFaction, UserProfileCommanderFaction.Key> {
    /**
     * @param profiles the ids of the profiles.
     * @return their commander factions.
     */
    List<UserProfileCommanderFaction> findByProfileIn(Collection<UUID> profiles);

    /**
     * @param profile the id of the profile.
     * @return the number of deleted factions.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserProfileCommanderFaction f WHERE f.profile = :profile")
    int deleteByProfile(@Param("profile") UUID profile);
}
