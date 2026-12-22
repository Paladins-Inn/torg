/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A faction in the choice of the commander factions of a user profile.
 *
 * @param slug    the slug, only sent as the value of the check box, never shown.
 * @param name    the display name.
 * @param cosm    the cosm of the faction as badge.
 * @param checked whether the commander runs missions and notes to operatives for the faction.
 */
public record FactionChoice(String slug, String name, CosmBadge cosm, boolean checked) {
}
