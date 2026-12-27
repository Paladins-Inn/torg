/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * Driven port: deletes the copies of user profiles that the former tables of the DCIS keep since the move to the
 * shared user profiles (ADR-064, data protection concept): {@code dcis_user_profile} with its roles and API keys. No
 * other code reads these tables, and no data object refers to them. Both methods do nothing if the tables do not exist,
 * so the application runs before and after the release that drops them; that release removes this port, its adapter,
 * and their callers.
 *
 * @author klenkes74
 * @since 4.1.0
 */
public interface FormerProfilePort {
    /**
     * Deletes the former copy of a profile in the transaction of the caller, the purge of the profile.
     *
     * @param profileId the id of the profile that the purge deletes; the copy has the same id.
     * @return the number of deleted copies: one, or zero without a copy.
     */
    int delete(UUID profileId);

    /**
     * Deletes the copies whose profile was purged before the purge deleted the copy too. It never deletes the copy of
     * a living account: the copy itself says that the account was closed at least three years before {@code now}, and
     * no user profile has its id or its identity (issuer and subject).
     *
     * @param now the time of the run.
     * @return the number of deleted copies.
     */
    int deleteExpired(Instant now);
}
