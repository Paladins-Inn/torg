/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: the account lifecycle (data protection concept, ADR-064). The methods without caller serve the
 * operational entry point of the application; the methods with caller serve the web and check the caller. A closed
 * account is kept for the retention (three years by default) and purged
 * afterwards, unless it is on retention hold.
 */
public interface AccountLifecycle {
    /**
     * Closes the account; a closed account keeps its first closing and purge time.
     *
     * @param id the id of the profile.
     * @return {@code true} if the profile exists.
     */
    boolean close(UUID id);

    /**
     * @param id   the id of the profile.
     * @param held whether the account is kept beyond its purge time.
     * @return {@code true} if the profile exists.
     */
    boolean setRetentionHold(UUID id, boolean held);

    /**
     * Closes an account for a caller: the owner closes the own account, an admin the account of another user. An
     * admin never closes the own account, so the last admin cannot lock the system out.
     *
     * @param id     the id of the profile.
     * @param caller the owner or an admin.
     * @return the closed profile; a closed profile keeps its first closing and purge time.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if an admin closes the own account.
     */
    UserProfile close(UUID id, SecurityCaller caller);

    /**
     * @param id     the id of the profile.
     * @param held   whether the account is kept beyond its purge time.
     * @param caller an admin.
     * @return the changed profile.
     * @throws ProfileAccessDeniedException if the caller is no admin.
     * @throws ProfileNotFoundException     if the profile does not exist.
     */
    UserProfile setRetentionHold(UUID id, boolean held, SecurityCaller caller);

    /**
     * Deletes the closed accounts whose purge time has come and that are not on hold, with their roles, attributes,
     * history, API keys, and link codes, and deletes the expired link codes.
     *
     * @return the number of purged accounts.
     */
    int purge();

    /**
     * @return the ids of the closed accounts whose purge time has come and that are not on hold.
     */
    List<UUID> findPurgeDue();

    /**
     * Deletes one closed account if it is still due for the purge, in one transaction: the account is locked, the
     * purge hooks of the application run ({@code UserProfilePurgeHook}), the account is deleted with its roles,
     * attributes, history, API keys, and link codes, and {@code UserProfileDeleted} is published. A failing hook rolls
     * the purge of this account back.
     *
     * @param id the id of the profile.
     * @return {@code true} if the account was purged; {@code false} if it is unknown, restored, on hold, or not due.
     */
    boolean purge(UUID id);

    /**
     * Deletes the link codes that have expired, whatever the state of their profiles. A code that nobody uses stays
     * in the database after its expiry until this method runs; an application that purges closed accounts one by one
     * ({@link #purge(UUID)}) calls it on its own schedule. Replicas MAY run it at the same time: it deletes by a
     * condition, so each expired code is deleted once and a second run finds nothing.
     *
     * @return the number of deleted link codes.
     */
    int purgeExpiredLinkCodes();
}
