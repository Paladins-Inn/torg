/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The XP of a faction in the rating of a decision point (ADR-062).
 *
 * @param faction      the localised name of the faction.
 * @param url          the detail page of the faction.
 * @param xp           the localised XP of the rating.
 * @param balanceAfter the localised XP balance after the booking of the rating.
 */
public record AwardRow(String faction, String url, String xp, String balanceAfter) {
}
