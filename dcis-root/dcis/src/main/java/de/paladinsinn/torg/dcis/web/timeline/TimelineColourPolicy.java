/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.timeline;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.Optional;

/**
 * Chooses the faction whose cosm colour an entry of the timeline takes, because a decision point may span several
 * factions. The rule is an interim rule until the user decides; this class is its only place.
 * <ul>
 *     <li>A rated decision point takes the faction with the most XP of the latest rating; of factions with the same XP,
 *     the first slug wins.</li>
 *     <li>A decision point without a rating, or a rating without awards, takes its first faction by slug.</li>
 * </ul>
 */
@Component
public class TimelineColourPolicy {
    private static final Comparator<FactionAward> MOST_XP_FIRST = Comparator.comparingInt(FactionAward::xp).reversed()
            .thenComparing(FactionAward::faction);

    /**
     * @param point the decision point.
     * @return the slug of the faction that gives the colour; empty if the decision point has no faction.
     */
    public Optional<String> colourFaction(final DecisionPoint point) {
        if (point.isRated()) {
            Optional<String> leading = point.getAwards().stream().min(MOST_XP_FIRST).map(FactionAward::faction);
            if (leading.isPresent()) {
                return leading;
            }
        }
        return point.getFactions().stream().min(Comparator.naturalOrder());
    }
}
