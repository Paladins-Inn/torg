/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.UUID;

/**
 * Driving port: giving an operative without owner a new owner (ADR-041).
 */
public interface OperativeOwnerCommand {
    /**
     * Gives an active operative without owner, for example a pseudonymized operative after its reactivation, the user
     * profile of a handler as new owner, and writes the history entry of the change ({@code Assigned operative to a new
     * owner} or the text of the user, ADR-053). The entry does not name the new owner, because the owner is visible to
     * the owner, ORGA, JUDGE, and ADMIN only.
     *
     * @param faction      the faction (tenant) slug.
     * @param id           the id of the operative.
     * @param owner        the id of the user profile of the new owner; an active profile with the role HANDLER.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller; must be JUDGE or ADMIN.
     * @return the operative with its new owner.
     * @throws OperativeNotFoundException      if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException  if the caller may not assign owners.
     * @throws OperativeNotAssignableException if the operative has an owner or is retired.
     * @throws InvalidOperativeException       if the owner is missing, is no active handler profile, owns an operative
     *                                         of the same name already, or if the text is too long.
     * @throws ConcurrentChangeException       if the operative was changed by another user in the meantime.
     */
    Operative assignOwner(String faction, UUID id, UUID owner, String historyEntry, OperativeCaller caller);
}
