/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.UserProfileBlacklistEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the blacklists of the user profiles (ADR-056).
 */
public interface UserProfileBlacklistRepository
        extends JpaRepository<UserProfileBlacklistEntry, UserProfileBlacklistEntry.Key> {
    /**
     * @param profiles the ids of the blocking profiles.
     * @return their entries.
     */
    List<UserProfileBlacklistEntry> findByProfileIn(Collection<UUID> profiles);
}
