/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One faction of the rating form of a decision point (ADR-062).
 *
 * @param slug    the slug of the faction, the name of the field is {@code xp.<slug>}.
 * @param faction the localised name of the faction.
 * @param xp      the value of the field.
 * @param balance the localised current XP balance of the faction.
 */
public record RatingRow(String slug, String faction, String xp, String balance) {
}
