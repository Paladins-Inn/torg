/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list of the decision points (ADR-062).
 *
 * @param frame             the layout data.
 * @param q                 the text searched in the name.
 * @param states            the options of the state filter.
 * @param factions          the options of the faction filter.
 * @param includeDeleted    whether deleted decision points are listed.
 * @param mayIncludeDeleted whether the reader may list deleted decision points (ADR-007).
 * @param canCreate         whether the reader may create decision points (ORGA, ADMIN).
 * @param tiles             the decision points of the page.
 * @param paging            the paging.
 */
public record DecisionPointListView(Frame frame, String q, List<Option> states, List<Option> factions,
                                    boolean includeDeleted,
                                    boolean mayIncludeDeleted, boolean canCreate, List<DecisionPointTileView> tiles,
                                    Paging paging) {
}
