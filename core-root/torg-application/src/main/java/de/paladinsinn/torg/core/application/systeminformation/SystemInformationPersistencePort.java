/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;

import java.util.Optional;
import java.util.UUID;

/** Driven port: persistence of the system information (ADR-059). */
public interface SystemInformationPersistencePort {
    /**
     * Inserts a message without version or updates a message with version, and writes it to the database at once, so
     * that the next save of the same use case sees it (one current message at most).
     *
     * @throws SystemInformationConflictException if the stored message has another version, or another message is
     *                                            current already.
     */
    SystemInformation save(SystemInformation message);

    Optional<SystemInformation> findById(UUID id);

    Optional<SystemInformation> findCurrent();

    /** @return one page of the old messages, the most recently archived first. */
    SystemInformationPage findArchived(int page, int size);
}
