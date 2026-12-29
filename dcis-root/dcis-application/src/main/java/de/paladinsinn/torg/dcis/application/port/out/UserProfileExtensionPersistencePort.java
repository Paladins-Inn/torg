/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port: the data that only the DCIS keeps for a shared user profile (ADR-056, ADR-064), in the tables
 * {@code dcis_user_profile_blacklist} and {@code dcis_user_profile_commander_faction}. Each holds a set of values per
 * profile, which an extension field of {@code torg-security} cannot hold. The rows reference {@code torg_user_profile}
 * and go with the profile ({@code ON DELETE CASCADE}).
 */
public interface UserProfileExtensionPersistencePort {
    /**
     * @param profiles the ids of profiles.
     * @return the blacklist of each of the profiles that blocks anybody; a profile without entries is missing.
     */
    Map<UUID, Set<UUID>> blacklists(Collection<UUID> profiles);

    /**
     * @param profiles the ids of profiles.
     * @return the commander factions of each of the profiles that has any; a profile without factions is missing.
     */
    Map<UUID, Set<String>> commanderFactions(Collection<UUID> profiles);

    /**
     * @param everyProfile whether the hidden profiles count too, not only the public ones.
     * @return the factions that an active commander has.
     */
    Set<String> usedCommanderFactions(boolean everyProfile);

    /**
     * Replaces the blacklist of a profile; joins the transaction of the use case.
     *
     * @param profile the id of the profile.
     * @param blocked the ids of the blocked profiles; empty for none.
     */
    void replaceBlacklist(UUID profile, Set<UUID> blocked);

    /**
     * Replaces the commander factions of a profile; joins the transaction of the use case.
     *
     * @param profile  the id of the profile.
     * @param factions the slugs of the factions; empty for none.
     */
    void replaceCommanderFactions(UUID profile, Set<String> factions);
}
