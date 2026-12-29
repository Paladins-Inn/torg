/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Who sees and changes which part of a user profile (ADR-056, ADR-064, data protection concept). The use cases enforce
 * the rules; the adapters use them only to hide controls and fields.
 * <ul>
 *     <li>The owner sees and edits the own profile, its contact data, credentials, API keys, and history.</li>
 *     <li>The admin sees, edits, locks, unlocks, and restores every profile and sees its identity.</li>
 *     <li>The owner closes the own account, except an admin: the last admin could lock the system out.</li>
 *     <li>The manager roles of the role policy see and manage every profile, closed ones included, but see neither its
 *     contact data nor its identity; without manager roles, the profiles of others are visible to the admin only, and
 *     the roles of the profile list see the lean view of the active profiles.</li>
 *     <li>With public profiles, an active, publicly visible profile is visible to everyone, anonymous users
 *     included.</li>
 *     <li>The roles of the search by id find every profile by its complete id in the profile list, whatever its state
 *     and visibility. They get the lean view of the list and no right on the profile.</li>
 *     <li>{@link RolePolicy} decides who grants and revokes which role.</li>
 *     <li>The history follows the visibility of its entries (ADR-053): {@code public} for every reader of the history,
 *     {@code private} for the roles that read every entry, the creator, and the owner, {@code secret} for the roles
 *     that read every entry only.</li>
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
     * @param caller the caller.
     * @return {@code true} if the caller holds a manager role of the role policy.
     */
    public boolean isManager(final SecurityCaller caller) {
        return !caller.isAnonymous() && policy.isManager(caller.roles());
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller sees the profile in full and edits it: the owner, an admin, or a manager.
     */
    public boolean manages(final SecurityCaller caller, final UserProfile profile) {
        return owns(caller, profile) || isAdmin(caller) || isManager(caller);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller sees the contact data and the credentials of the profile (email, Discord id,
     *         DriveThruRPG key): the owner or an admin.
     */
    public boolean seesContactData(final SecurityCaller caller, final UserProfile profile) {
        return owns(caller, profile) || isAdmin(caller);
    }

    /**
     * @param caller  the viewer.
     * @param profile the shown profile.
     * @return the viewer for the decisions of the extensions of the application.
     */
    public FragmentViewer viewer(final SecurityCaller caller, final UserProfile profile) {
        return new FragmentViewer(owns(caller, profile), manages(caller, profile), caller.roles(), profile.getRoles());
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller sees the list of the profiles: an admin and a manager see all fields, a role
     *         of the profile list of the role policy only name, user name, and roles.
     */
    public boolean listsProfiles(final SecurityCaller caller) {
        return !caller.isAnonymous() && (policy.listsProfiles(caller.roles()) || policy.isManager(caller.roles()));
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller lists every profile with every filter, locked and closed ones included: an
     *         admin or a manager.
     */
    public boolean listsAll(final SecurityCaller caller) {
        return isAdmin(caller) || isManager(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller finds every profile by its complete id in the profile list.
     */
    public boolean searchesById(final SecurityCaller caller) {
        return !caller.isAnonymous() && policy.searchesById(caller.roles());
    }

    /**
     * @return {@code true} if active, publicly visible profiles are visible to everyone.
     */
    public boolean publicProfiles() {
        return policy.rules().publicProfiles();
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller sees the profile at all: in full if it manages it, else the lean view, which
     *         like the profile list covers only active profiles (locked and closed profiles answer as not found); with
     *         public profiles also every active, publicly visible profile.
     */
    public boolean sees(final SecurityCaller caller, final UserProfile profile) {
        return manages(caller, profile) || profile.isActive()
                && (listsProfiles(caller) || publicProfiles() && profile.isPubliclyVisible());
    }

    /**
     * @param caller    the caller.
     * @param profileId the id of a profile.
     * @return {@code true} if the caller lists and revokes the API keys of the profile: the owner, an admin, or a
     *         key-viewer role of the role policy.
     */
    public boolean managesKeys(final SecurityCaller caller, final UUID profileId) {
        return caller.owns(profileId) || isAdmin(caller)
                || !caller.isAnonymous() && policy.isKeyViewer(caller.roles());
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller closes the account: whoever manages the profile, but no admin the own account,
     *         so that the last admin never locks the system out.
     */
    public boolean closes(final SecurityCaller caller, final UserProfile profile) {
        return manages(caller, profile) && !(owns(caller, profile) && isAdmin(caller));
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller opens the closed account again: an admin, a restore role of the role policy,
     *         or the owner if the role policy lets owners restore.
     */
    public boolean restores(final SecurityCaller caller, final UserProfile profile) {
        return isAdmin(caller) || !caller.isAnonymous() && policy.isRestorer(caller.roles())
                || policy.rules().ownerRestores() && owns(caller, profile);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller may restore some profile: an admin, a restore role, or anybody signed in if
     *         the role policy lets owners restore their own profile.
     */
    public boolean restoresAny(final SecurityCaller caller) {
        return isAdmin(caller) || !caller.isAnonymous()
                && (policy.isRestorer(caller.roles()) || policy.rules().ownerRestores());
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller reloads the roles of a profile from the identity provider: an admin or a
     *         manager.
     */
    public boolean reloadsRoles(final SecurityCaller caller) {
        return isAdmin(caller) || isManager(caller);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile.
     * @return {@code true} if the caller reads the history of the profile: whoever manages it, and with public profiles
     *         whoever sees it; the visibility of each entry decides further ({@link #visibleHistory}).
     */
    public boolean readsHistory(final SecurityCaller caller, final UserProfile profile) {
        return manages(caller, profile) || publicProfiles() && sees(caller, profile);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller reads every entry of every history: an admin or a role of
     *         {@code historyReadAllRoles}.
     */
    public boolean readsAllHistory(final SecurityCaller caller) {
        return !caller.isAnonymous() && policy.readsAllHistory(caller.roles());
    }

    /**
     * @param caller  the caller.
     * @param profile the profile whose history the caller reads.
     * @return the visibilities whose entries the caller reads in full; a caller who reads only {@code public} entries
     *         also reads the {@code private} entries it created ({@link #seesEntry}).
     */
    public Set<HistoryVisibility> visibleHistory(final SecurityCaller caller, final UserProfile profile) {
        if (readsAllHistory(caller)) {
            return EnumSet.allOf(HistoryVisibility.class);
        }
        if (owns(caller, profile)) {
            return EnumSet.of(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE);
        }
        return EnumSet.of(HistoryVisibility.PUBLIC);
    }

    /**
     * @param caller  the caller.
     * @param profile the profile whose history the caller reads.
     * @param event   an entry of the history.
     * @return {@code true} if the caller reads the entry.
     */
    public boolean seesEntry(final SecurityCaller caller, final UserProfile profile, final ProfileHistoryEvent event) {
        return visibleHistory(caller, profile).contains(event.visibility())
                || event.visibility() == HistoryVisibility.PRIVATE && caller.owns(event.creatorProfileId());
    }

    /**
     * @param caller  the caller.
     * @param profile the profile whose history the caller reads.
     * @param event   an entry of the history.
     * @return {@code true} if the caller sees the creator of the entry, which is personal data (ADR-053): the roles that
     *         read every entry, the owner of the profile, and the creator.
     */
    public boolean seesCreator(final SecurityCaller caller, final UserProfile profile,
                               final ProfileHistoryEvent event) {
        return readsAllHistory(caller) || owns(caller, profile) || caller.owns(event.creatorProfileId());
    }

    /**
     * @param caller the caller.
     * @return the visibilities of the manual history entries that the caller adds; empty for anonymous callers and
     *         callers without profile (ADR-053).
     */
    public Set<HistoryVisibility> manualHistoryVisibilities(final SecurityCaller caller) {
        if (caller.isAnonymous() || caller.profileId() == null) {
            return EnumSet.noneOf(HistoryVisibility.class);
        }
        return policy.manualHistoryVisibilities(caller.roles());
    }
}
