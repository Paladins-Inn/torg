/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;

/**
 * Search criteria for decision points (ADR-062). Decision points span factions, so the faction is a filter, not the
 * tenant of the search.
 *
 * @param text           the text the name contains (case-insensitive); {@code null} or blank for any.
 * @param faction        the slug of a faction the decision points span; {@code null} for the points of all factions.
 * @param state          the state of the decision points; {@code null} for any.
 * @param includeDeleted {@code true} to include deleted decision points; only {@code ADMIN}, {@code JUDGE}, and
 *                       {@code ORGA} may ask for them (ADR-007, {@link DeletedEntries}).
 * @author klenkes74
 * @since 2.1.1
 */
public record DecisionPointFilter(String text, String faction, DecisionPointState state, boolean includeDeleted) {
    /** @return a filter matching all active decision points of all factions. */
    public static DecisionPointFilter all() {
        return new DecisionPointFilter(null, null, null, false);
    }
}
