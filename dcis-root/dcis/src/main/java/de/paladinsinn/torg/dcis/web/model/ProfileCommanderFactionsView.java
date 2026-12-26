/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

/**
 * The Commander factions tab of a user profile (ADR-056, ADR-064), for the viewers who manage the profile.
 *
 * @param t         the localizer for every visible text.
 * @param commander whether the profile has the role {@code COMMANDER}; only a commander chooses factions.
 * @param factions  the chosen factions.
 * @param editUrl   the form of the commander factions; {@code null} unless the viewer may change them (the owner and
 *                  the admins) and the profile is a commander.
 */
public record ProfileCommanderFactionsView(MessageLocalizer t, boolean commander, CommanderFactionsView factions,
                                           String editUrl) {
}
