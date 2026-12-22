/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.Set;

/**
 * Who sees and changes which part of a user profile (ADR-056, {@code roles.adoc}, data protection concept). The use
 * cases enforce the rules; the adapters use them only to hide controls and fields.
 *
 * <ul>
 *     <li>An active, publicly visible profile is visible to everyone, anonymous users included.</li>
 *     <li>The owner, {@code JUDGE}, and {@code ADMIN} see and manage every profile, deactivated ones included: they edit
 *     it, deactivate it, restore it, and see its blacklist. {@code ORGA} has no rights on the profiles of other
 *     users ({@code orga-management.feature}).</li>
 *     <li>The email address and the Discord ID are visible to the owner and {@code ADMIN} only; issuer and subject to
 *     {@code ADMIN} only.</li>
 *     <li>{@link UserProfileRolePolicy} decides who grants and removes which role; {@code JUDGE} and {@code ADMIN} reload
 *     the roles from the identity provider.</li>
 * </ul>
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
    /** The role that sees the identity and the contact data of every profile, and changes roles. */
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
        return (!profile.isDeleted() && profile.isPubliclyVisible()) || manages(caller, profile);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller may edit, deactivate, and restore the profile and see its blacklist.
     */
    public static boolean manages(final OperativeCaller caller, final UserProfile profile) {
        return owns(caller, profile) || managesAll(caller);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller may see the email address and the Discord ID.
     */
    public static boolean seesContact(final OperativeCaller caller, final UserProfile profile) {
        return owns(caller, profile) || isAdmin(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller may see issuer and subject of every profile.
     */
    public static boolean seesIdentity(final OperativeCaller caller) {
        return isAdmin(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller may change every role of every profile; {@link UserProfileRolePolicy} decides
     *         the single roles.
     */
    public static boolean changesRoles(final OperativeCaller caller) {
        return isAdmin(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller may reload the roles of every profile from the identity provider.
     */
    public static boolean reloadsRoles(final OperativeCaller caller) {
        return managesAll(caller);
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
