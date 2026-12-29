/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;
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
     * @param everyProfile whether the hidden profiles count too, not only the public ones.
     * @return the slugs of the factions of the active profiles with the role {@code commander}.
     */
    @Query(value = "SELECT DISTINCT f.faction_slug FROM dcis_user_profile_commander_faction f"
            + " JOIN torg_user_profile p ON p.id = f.user_profile_id"
            + " JOIN torg_user_profile_role r ON r.user_profile_id = p.id AND r.role = 'commander'"
            + " WHERE p.locked IS NULL AND p.closed_at IS NULL AND (:everyProfile OR p.publicly_visible)",
            nativeQuery = true)
    Set<String> findUsed(@Param("everyProfile") boolean everyProfile);
}
