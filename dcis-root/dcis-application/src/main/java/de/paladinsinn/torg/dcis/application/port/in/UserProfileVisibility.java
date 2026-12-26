/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.Set;

/**
 * Who sees which user profile and changes the data that only the DCIS keeps (ADR-056, {@code roles.adoc}, data protection
 * concept). The use cases of the DCIS enforce the rules on its read model; the adapters use them only to hide controls.
 *
 * <ul>
 *     <li>An active, publicly visible profile is visible to everyone, anonymous users included.</li>
 *     <li>The owner, {@code JUDGE}, and {@code ADMIN} see and manage every profile, deactivated ones included: they see
 *     and edit its blacklist. {@code ORGA} has no rights on the profiles of other users
 *     ({@code orga-management.feature}).</li>
 *     <li>The owner and {@code ADMIN} change the commander factions.</li>
 * </ul>
 *
 * <p>These are the rules that {@code torg-security} applies to the shared profiles with the configuration of the DCIS
 * ({@code torg.security.visibility.public-profiles}, the manager role {@code judge}, ADR-064); a test of the DCIS keeps
 * both in step. Everything else of a profile (contact data, roles, lifecycle, API keys) follows the rules of
 * {@code torg-security} alone.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class UserProfileVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private UserProfileVisibility() {
    }

    /** The roles that manage every user profile. */
    public static final Set<String> MANAGERS = Set.of("JUDGE", "ADMIN");
    /** The role that changes the commander factions of every profile. */
    public static final String ADMIN = "ADMIN";

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller owns the profile: the caller has the immutable OpenID Connect identity
     *         (issuer and subject) of the profile. The user name decides nothing, because it can change (ADR-056).
     */
    public static boolean owns(final OperativeCaller caller, final UserProfile profile) {
        return caller.hasIdentity(profile.getIssuer(), profile.getSubject());
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller manages every profile ({@code JUDGE}, {@code ADMIN}).
     */
    public static boolean managesAll(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(MANAGERS::contains);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller may see the profile.
     */
    public static boolean sees(final OperativeCaller caller, final UserProfile profile) {
        return (profile.isActive() && profile.isPubliclyVisible()) || manages(caller, profile);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller may see the profile in full and see and edit its blacklist.
     */
    public static boolean manages(final OperativeCaller caller, final UserProfile profile) {
        return owns(caller, profile) || managesAll(caller);
    }

    /**
     * Deactivated profiles are blocked accounts (data protection concept): only {@code JUDGE} and {@code ADMIN} list
     * them. This is an exception to ADR-007, which also lets {@code ORGA} list deleted entries (ADR-056).
     *
     * @param caller the caller.
     * @return {@code true} if the caller may list deactivated profiles.
     */
    public static boolean listsDeleted(final OperativeCaller caller) {
        return managesAll(caller);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller may change the commander factions of the profile: the owner and {@code ADMIN}.
     */
    public static boolean changesCommanderFactions(final OperativeCaller caller, final UserProfile profile) {
        return owns(caller, profile) || isAdmin(caller);
    }

    private static boolean isAdmin(final OperativeCaller caller) {
        return caller.roles().contains(ADMIN);
    }
}
