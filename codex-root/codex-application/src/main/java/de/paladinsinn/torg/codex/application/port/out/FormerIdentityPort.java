/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * Driven port deleting the copies of user profiles that the table {@code torg_editorial_identity} keeps since the
 * editorial identities became user profiles (ADR-064, data protection concept). No other code reads the table, and no
 * audit row refers to it. Both methods do nothing if the table does not exist; the release that drops the table removes
 * this port, its adapter, and their callers.
 */
public interface FormerIdentityPort {
    /**
     * Deletes the former editorial identity of a user profile in the transaction of the caller, the purge of the
     * profile.
     *
     * @param profile the id of the profile that the purge deletes; the identity has the same id
     * @return the number of deleted identities: one, or zero without an identity
     */
    int delete(UUID profile);

    /**
     * Deletes the identities whose user profile was purged before the purge deleted the identity too. It never deletes
     * the identity of a living account: the identity itself is closed, not on hold, and past its purge time, and no
     * user profile has its id or its issuer and subject.
     *
     * @param now the time of the run
     * @return the number of deleted identities
     */
    int deleteExpired(Instant now);
}
