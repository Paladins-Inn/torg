/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: changes the system information (ADR-059). Its methods run in read-write transactions (ADR-049). Every
 * method needs an admin.
 */
public interface SystemInformationCommand {
    /**
     * Creates a new current message. The former current message becomes an old message.
     *
     * @throws InvalidSystemInformationException      if the draft violates the rules.
     * @throws SystemInformationAccessDeniedException if the caller is no admin.
     */
    SystemInformation publish(SystemInformationDraft draft, SystemInformationCaller caller);

    /**
     * Changes a message, current or old. An old message becomes the current message again only if the change moves
     * its time window and the new window has not ended; the former current message then becomes an old message.
     * Otherwise an old message stays old.
     *
     * @param version the version of the message that the caller changed.
     * @throws SystemInformationNotFoundException     if there is no message with the id.
     * @throws SystemInformationConflictException     if the message has another version.
     * @throws InvalidSystemInformationException      if the draft violates the rules.
     * @throws SystemInformationAccessDeniedException if the caller is no admin.
     */
    SystemInformation edit(UUID id, Long version, SystemInformationDraft draft, SystemInformationCaller caller);

    /**
     * Deletes the current message: it becomes an old message. Old messages are never purged.
     *
     * @return the message that was current; empty if there was none.
     * @throws SystemInformationAccessDeniedException if the caller is no admin.
     */
    Optional<SystemInformation> withdraw(SystemInformationCaller caller);
}
