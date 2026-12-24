/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The operatives of a handler as tiles: the Operatives tab of the user profile.
 *
 * @param t      the localizer.
 * @param tiles  the operatives of the page.
 * @param paging the paging.
 */
public record OperativeTilesView(MessageLocalizer t, List<Tile> tiles, Paging paging) {
}
