/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.Objects;
import java.util.UUID;

/**
 * Who sees and changes which part of a user profile (ADR-064, data protection concept). The use cases enforce the
 * rules; the adapters use them only to hide controls and fields.
 * <ul>
 *     <li>The owner sees and edits the own profile, its contact data, credentials, API keys, and history.</li>
 *     <li>The admin sees, edits, locks, unlocks, and restores every profile and sees its identity; the profiles of
 *     others are visible to the admin only.</li>
 *     <li>{@link RolePolicy} decides who grants and revokes which role.</li>
 * </ul>
 */
public final class ProfileAccess {
    private final RolePolicy policy;

    /**
     * @param policy the role policy of the application.
     */
    public ProfileAccess(final RolePolicy policy) {
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    /**
     * @return the role policy.
     */
    public RolePolicy policy() {
        return policy;
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller has the immutable identity of the profile; the user name decides nothing.
     */
    public boolean owns(final SecurityCaller caller, final UserProfile profile) {
        return caller.hasIdentity(profile.getIssuer(), profile.getSubject());
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller is a signed-in admin.
     */
    public boolean isAdmin(final SecurityCaller caller) {
        return !caller.isAnonymous() && policy.isAdmin(caller.roles());
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller sees and edits the profile: the owner or an admin.
     */
    public boolean manages(final SecurityCaller caller, final UserProfile profile) {
        return owns(caller, profile) || isAdmin(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller sees the list of the profiles: an admin sees all fields, a role of the
     *         profile list of the role policy only name, user name, and roles.
     */
    public boolean listsProfiles(final SecurityCaller caller) {
        return !caller.isAnonymous() && policy.listsProfiles(caller.roles());
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller sees the profile at all: in full if it manages it, else the lean view, which
     *         like the profile list covers only active profiles (locked and closed profiles answer as not found).
     */
    public boolean sees(final SecurityCaller caller, final UserProfile profile) {
        return manages(caller, profile) || listsProfiles(caller) && profile.isActive();
    }

    /**
     * @param caller    the caller.
     * @param profileId the id of a profile.
     * @return {@code true} if the caller lists and revokes the API keys of the profile: the owner or an admin.
     */
    public boolean managesKeys(final SecurityCaller caller, final UUID profileId) {
        return caller.owns(profileId) || isAdmin(caller);
    }
}
