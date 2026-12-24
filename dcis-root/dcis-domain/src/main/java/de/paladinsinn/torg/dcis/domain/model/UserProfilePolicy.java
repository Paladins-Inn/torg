/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * DCIS rules of a user profile (ADR-056): the name has 1 to {@value #NAME_MAX_LENGTH} characters, the optional email
 * address at most {@value #EMAIL_MAX_LENGTH}, the optional Discord ID at most {@value #DISCORD_ID_MAX_LENGTH}, a
 * profile never blocks itself, the time zone is a known IANA zone id ({@link TimeZoneIds}), and a change of the
 * roles names the new roles. No role is fixed: a change may remove every role, {@code HANDLER} included (ADR-056).
 * Validated in the use case per constitution §I.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class UserProfilePolicy {
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the email address (RFC 5321). */
    public static final int EMAIL_MAX_LENGTH = 254;
    /** Maximum length of the Discord ID. */
    public static final int DISCORD_ID_MAX_LENGTH = 32;
    /** The profile blocks itself. */
    public static final String BLACKLIST_SELF = "violation.blacklist-self";
    /** The blacklist names a profile that does not exist. */
    public static final String UNKNOWN_USER = "violation.unknown-user";
    /** An admin removes the role {@code ADMIN} from their own profile and would lock the system out. */
    public static final String OWN_ADMIN_ROLE = "violation.own-admin-role";
    /** The commander factions of a profile without the role {@code COMMANDER}. */
    public static final String COMMANDER_ROLE_REQUIRED = "violation.commander-role-required";
    /** The resignation names a role that nobody resigns: only {@code JUDGE} and {@code ORGA} are resigned. */
    public static final String RESIGN_ROLE = "violation.resign-role";
    /** The resignation names a role that the profile does not hold (args the role). */
    public static final String ROLE_NOT_HELD = "violation.role-not-held";

    /**
     * @param profile the profile to check.
     * @return the violations found as translatable codes; empty if the profile is valid.
     */
    public List<Violation> violationsOf(final UserProfile profile) {
        List<Violation> result = new ArrayList<>();

        String name = profile.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, 1, NAME_MAX_LENGTH));
        }
        if (profile.getEmail() != null && profile.getEmail().length() > EMAIL_MAX_LENGTH) {
            result.add(Violation.of("email", Violation.LENGTH, 0, EMAIL_MAX_LENGTH));
        }
        if (profile.getDiscordId() != null && profile.getDiscordId().length() > DISCORD_ID_MAX_LENGTH) {
            result.add(Violation.of("discordId", Violation.LENGTH, 0, DISCORD_ID_MAX_LENGTH));
        }
        if (!TimeZoneIds.isKnown(profile.getTimeZone())) {
            result.add(Violation.of("timeZone", Violation.TIME_ZONE));
        }
        if (profile.getBlacklist().contains(profile.getId())) {
            result.add(Violation.of("blacklist", BLACKLIST_SELF));
        }
        return List.copyOf(result);
    }

    /**
     * @param requested the roles a change asks for; an empty set removes every role.
     * @return the violation {@link Violation#REQUIRED} if the change names no set of roles; empty otherwise.
     */
    public List<Violation> violationsOfRoles(final Set<UserRole> requested) {
        if (requested == null) {
            return List.of(Violation.of("roles", Violation.REQUIRED));
        }
        return List.of();
    }
}
