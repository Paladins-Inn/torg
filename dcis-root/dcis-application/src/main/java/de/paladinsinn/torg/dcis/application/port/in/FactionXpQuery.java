/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.FactionXp;

import java.util.Map;

/**
 * Driving port: reading the XP balances of the factions (ADR-062). Public.
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface FactionXpQuery {
    /**
     * @param faction the faction slug.
     * @return the XP account of the faction; balance {@code 0} and no version if nothing was booked yet.
     * @throws FactionNotFoundException if the faction does not exist or is deleted.
     */
    FactionXp balance(String faction);

    /**
     * @return the XP accounts of all factions that are not deleted, by faction slug in the order of the slugs; factions
     *         without a booking have the balance {@code 0}.
     */
    Map<String, FactionXp> balances();
}
