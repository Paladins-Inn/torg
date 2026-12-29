/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Set;

/**
 * What the form of a decision point showed when the user opened it. A rating makes a decision point public, so a change
 * of a decision point that was rated meanwhile is refused; a faction that somebody else removed does not come back.
 *
 * @param rated    whether the form showed the decision point as rated.
 * @param factions the slugs of the factions that the form showed as assigned.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public record DecisionPointShown(boolean rated, Set<String> factions) {
}
