/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.FactionXpAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Spring Data repository of the XP accounts of the factions (ADR-062), by the id of the faction.
 */
public interface FactionXpAccountRepository extends JpaRepository<FactionXpAccount, UUID> {
}
