/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.UUID;

/**
 * Driving port: assigning an operative to another owner (ADR-041).
 */
public interface OperativeOwnerCommand {
    /**
     * Gives an operative the user profile of a handler as new owner: an active, a retired, or a deleted
     * (pseudonymized) one, with or without a present owner. The state and the data of the operative stay: a deleted
     * operative stays deleted until its new owner reactivates it, and the removed data is not restored. An uploaded
     * portrait of the former owner goes to the new owner (ADR-042).
     *
     * <p>The history of the operative gets two entries (ADR-053): a {@code public} one ({@code Assigned operative to a
     * new owner} or the text of the user), which names no owner, and a {@code private} one with the ids of the user
     * profiles of the former and the new owner. The histories of both user profiles get a {@code private} entry with the
     * id of the operative. If the profile owns the operative already, nothing changes, and no entry is written.</p>
     *
     * @param faction      the faction (tenant) slug.
     * @param id           the id of the operative.
     * @param owner        the id of the user profile of the new owner; an active profile with the role HANDLER.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller; must be ORGA, JUDGE, or ADMIN.
     * @return the operative with its new owner.
     * @throws OperativeNotFoundException     if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException if the caller may not assign owners.
     * @throws InvalidOperativeException      if the owner is missing, is no active handler profile, owns an operative
     *                                        of the same name already, or if the text is too long.
     * @throws ConcurrentChangeException      if the operative was changed by another user in the meantime.
     */
    Operative assignOwner(String faction, UUID id, UUID owner, String historyEntry, OperativeCaller caller);
}
