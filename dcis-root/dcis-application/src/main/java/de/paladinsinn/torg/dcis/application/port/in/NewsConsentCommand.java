/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * Driving port: the consent of the handler to the naming of an operative in articles of Core Earth News (ADR-041,
 * ADR-065). Every change writes a legal entry into the history (ADR-053) and keeps the evidences up to date, all in one
 * transaction: without them, the change does not take place ({@link LegalEntryNotWrittenException}).
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentCommand {
    /**
     * Stores the consent of the handler, or renews it with the present version of the declaration. A consent with the
     * present version changes nothing.
     *
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @param grant   the declaration that the handler confirmed.
     * @param caller  the caller; must be the owner of the operative.
     * @throws OperativeNotFoundException              if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException          if the caller is not the owner; nobody consents for the owner.
     * @throws OperativePseudonymizedException         if the operative is pseudonymized and retired.
     * @throws InvalidOperativeException               if the declaration is not confirmed, or the request names no
     *                                                 version or no language of it.
     * @throws NewsConsentDeclarationChangedException  if the request names another version than the present one.
     * @throws ConcurrentChangeException               if the operative was changed by another user in the meantime.
     */
    void grant(String faction, UUID id, NewsConsentGrant grant, OperativeCaller caller);

    /**
     * Ends the consent with effect for the future. Without a consent, nothing changes.
     *
     * @param faction            the faction (tenant) slug.
     * @param id                 the id of the operative.
     * @param requestedByHandler whether the caller states that the handler requested the withdrawal; an admin who is
     *                           not the handler has to.
     * @param caller             the caller; the owner of the operative or an admin.
     * @throws OperativeNotFoundException     if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException if the caller is neither the owner nor an admin.
     * @throws InvalidOperativeException      if an admin does not state that the handler requested it.
     * @throws ConcurrentChangeException      if the operative was changed by another user in the meantime.
     */
    void withdraw(String faction, UUID id, boolean requestedByHandler, OperativeCaller caller);

    /**
     * Ends the consents of all operatives of a user profile whose account is closed. It joins the transaction of the
     * closing: without the legal entries, the account stays open.
     *
     * @param profile the id of the closed user profile.
     * @param actor   the id of the user profile that closed it; {@code null} for the system.
     * @return the number of ended consents.
     */
    int endForClosedAccount(UUID profile, UUID actor);
}
