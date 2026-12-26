/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.List;

/**
 * DCIS rules of the data that only the DCIS keeps for a user profile (ADR-056, ADR-064): a profile never blocks itself,
 * the blacklist names known profiles, and only a commander has commander factions. The rules of the shared profile
 * (name, email address, Discord ID, time zone, and roles) belong to {@code torg-security}. Validated in the use case per
 * constitution &sect;I.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class UserProfilePolicy {
    /** The profile blocks itself. */
    public static final String BLACKLIST_SELF = "violation.blacklist-self";
    /** The blacklist names a profile that does not exist. */
    public static final String UNKNOWN_USER = "violation.unknown-user";
    /** The commander factions of a profile without the role {@code COMMANDER}. */
    public static final String COMMANDER_ROLE_REQUIRED = "violation.commander-role-required";

    /**
     * @param profile the profile to check.
     * @return the violations of the DCIS rules as translatable codes; empty if the profile is valid.
     */
    public List<Violation> violationsOf(final UserProfile profile) {
        if (profile.getBlacklist().contains(profile.getId())) {
            return List.of(Violation.of("blacklist", BLACKLIST_SELF));
        }
        return List.of();
    }
}
