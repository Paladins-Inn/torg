/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Set;

/**
 * What the form of a mission showed when the user opened it. A change that would publish or withdraw something unseen is
 * refused, and a faction that somebody else removed does not come back.
 *
 * @param published whether the form showed the mission as published.
 * @param factions  the slugs of the factions that the form showed as assigned.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public record MissionShown(boolean published, Set<String> factions) {
}
