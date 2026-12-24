/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reads the system information (ADR-059). Its methods run in read-only transactions (ADR-049).
 */
public interface SystemInformationQuery {
    /** @return the current message, whether its time window has started or not; empty if there is none. */
    Optional<SystemInformation> findCurrent();

    /** @return the current message if its time window contains the present; this is what the bar shows. */
    Optional<SystemInformation> findShown();

    /**
     * Reads one message, current or old.
     *
     * @throws SystemInformationAccessDeniedException if the caller is no admin.
     */
    Optional<SystemInformation> findById(UUID id, SystemInformationCaller caller);

    /**
     * Lists the old messages, the most recently archived first.
     *
     * @param page the page number, starting at 0; a negative number reads the first page.
     * @param size the page size; it is limited to 1 to {@value SystemInformationService#MAX_PAGE_SIZE}.
     * @throws SystemInformationAccessDeniedException if the caller is no admin.
     */
    SystemInformationPage findHistory(int page, int size, SystemInformationCaller caller);
}
