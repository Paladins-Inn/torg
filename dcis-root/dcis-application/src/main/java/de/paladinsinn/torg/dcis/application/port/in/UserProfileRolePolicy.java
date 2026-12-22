/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Who grants and removes which role of a user profile (ADR-056). The use cases enforce the rules; the adapters use them
 * only to show the controls that the caller may use.
 *
 * <ul>
 *     <li>{@code ADMIN} grants and removes every role of every profile. The use case still keeps the role
 *     {@code ADMIN} of the own profile of an admin.</li>
 *     <li>{@code ORGA} appoints judges: it grants and removes the role {@code JUDGE} of the profiles of other users,
 *     never {@code ORGA} or {@code ADMIN}, and never of the own profile.</li>
 *     <li>The owner of a profile sets the roles {@link #SELF_SERVICE} ({@code HANDLER} and {@code COMMANDER}) of the own
 *     profile, and resigns the roles {@link #RESIGNABLE} ({@code JUDGE} and {@code ORGA}) that the profile holds.
 *     No role is fixed: the owner removes {@code HANDLER} like {@code COMMANDER}.</li>
 *     <li>Nobody else grants or removes a role; {@code JUDGE} appoints nobody.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class UserProfileRolePolicy {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private UserProfileRolePolicy() {
    }

    /** The roles that a user sets for the own profile. */
    public static final Set<UserRole> SELF_SERVICE = Collections.unmodifiableSet(
            EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER));
    /** The roles that only their holder resigns from the own profile (and an admin removes). */
    public static final Set<UserRole> RESIGNABLE = Collections.unmodifiableSet(
            EnumSet.of(UserRole.JUDGE, UserRole.ORGA));
    /** The role that appoints judges. */
    public static final String ORGA = "ORGA";

    /**
     * @param caller  the caller.
     * @param profile the profile that gets the role.
     * @param role    the role.
     * @return {@code true} if the caller may grant the role to the profile.
     */
    public static boolean mayGrant(final OperativeCaller caller, final UserProfile profile, final UserRole role) {
        if (isAdmin(caller)) {
            return true;
        }
        if (UserProfileVisibility.owns(caller, profile)) {
            return SELF_SERVICE.contains(role);
        }
        return appointsJudge(caller, role);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile that loses the role.
     * @param role    the role.
     * @return {@code true} if the caller may remove the role from the profile.
     */
    public static boolean mayRemove(final OperativeCaller caller, final UserProfile profile, final UserRole role) {
        if (isAdmin(caller)) {
            return true;
        }
        if (UserProfileVisibility.owns(caller, profile)) {
            return SELF_SERVICE.contains(role) || RESIGNABLE.contains(role);
        }
        return appointsJudge(caller, role);
    }

    /**
     * The roles of the role form of another profile, or of the own profile of an admin: the roles that the caller may
     * both grant and remove. The own profile of any other user shows the self-service form and the resignation
     * instead.
     *
     * @param caller  the caller.
     * @param profile the profile.
     * @return the roles the caller may set for the profile; empty if the caller sets none.
     */
    public static Set<UserRole> settableRoles(final OperativeCaller caller, final UserProfile profile) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        // Every role that a caller may grant, the caller may also remove (admin: all; owner: the self-service roles,
        // which are removable; orga: JUDGE of other profiles), so the roles that the caller may grant are the roles of
        // the form.
        Arrays.stream(UserRole.values())
                .filter(role -> mayGrant(caller, profile, role))
                .forEach(result::add);
        return Collections.unmodifiableSet(result);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return the roles that the caller may resign from the profile: the held roles of {@link #RESIGNABLE} if the
     *         caller owns the profile; empty otherwise.
     */
    public static Set<UserRole> resignableRoles(final OperativeCaller caller, final UserProfile profile) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        if (UserProfileVisibility.owns(caller, profile)) {
            RESIGNABLE.stream().filter(profile::hasRole).forEach(result::add);
        }
        return Collections.unmodifiableSet(result);
    }

    private static boolean appointsJudge(final OperativeCaller caller, final UserRole role) {
        return role == UserRole.JUDGE && caller.roles().contains(ORGA);
    }

    private static boolean isAdmin(final OperativeCaller caller) {
        return caller.roles().contains(UserProfileVisibility.ADMIN);
    }
}
