/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.domain.LinkCode;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

/**
 * Driven port: the one-time link codes (ADR-064), table {@code torg_user_profile_link_code}. A table, because the
 * application runs with several replicas.
 */
public interface LinkCodePersistencePort {
    /**
     * Stores a new code and deletes the older codes of the same profile and purpose in one transaction.
     *
     * @param code the new code.
     */
    void replace(LinkCode code);

    /**
     * @param digests the candidate digests of a presented code.
     * @param purpose the purpose.
     * @return the code whose digest is one of them, if it exists.
     */
    Optional<LinkCode> find(Collection<String> digests, String purpose);

    /**
     * @param code the code to delete; nothing happens if it is gone.
     */
    void delete(LinkCode code);

    /**
     * @param now the current time.
     * @return the number of deleted codes that expired at or before the time.
     */
    int purgeExpired(Instant now);
}
