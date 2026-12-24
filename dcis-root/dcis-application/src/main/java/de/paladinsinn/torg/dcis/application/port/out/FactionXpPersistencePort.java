/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the XP accounts of the factions (ADR-062).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface FactionXpPersistencePort {
    /**
     * @param faction the id of the faction.
     * @return the stored account of the faction; empty if nothing was booked yet.
     */
    Optional<FactionXp> find(UUID faction);

    /**
     * @return all stored accounts.
     */
    List<FactionXp> findAll();

    /**
     * Stores the account and its history entry in one transaction: both are stored, or neither (ADR-053). An account
     * without version is created; an account with version must have the stored version (optimistic locking).
     *
     * @param account the account.
     * @param entry   the history entry of the faction.
     * @return the persisted account with its new version.
     * @throws de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException if the account has changed or
     *                                                                                 was created meanwhile.
     */
    FactionXp save(FactionXp account, HistoryEntry entry);
}
