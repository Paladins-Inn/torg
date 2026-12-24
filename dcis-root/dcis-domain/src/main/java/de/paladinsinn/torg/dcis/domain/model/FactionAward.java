/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Objects;

/**
 * The XP that the rating of a decision point gives to one faction, and the XP balance of the faction after the
 * booking (ADR-062).
 *
 * @param faction      the slug of the faction.
 * @param xp           the XP of the rating.
 * @param balanceAfter the XP balance of the faction after the booking of the rating.
 * @author klenkes74
 * @since 2.1.1
 */
public record FactionAward(String faction, int xp, int balanceAfter) {
    /**
     * Validates the award.
     *
     * @param faction      the slug of the faction.
     * @param xp           the XP of the rating.
     * @param balanceAfter the balance after the booking.
     */
    public FactionAward {
        Objects.requireNonNull(faction, "faction");
    }
}
