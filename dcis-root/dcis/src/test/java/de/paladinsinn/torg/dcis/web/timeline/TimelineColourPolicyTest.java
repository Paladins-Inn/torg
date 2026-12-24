/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.timeline;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The interim rule for the colour of an entry of the timeline (ADR-062): the faction with the most XP of the latest
 * rating, the first slug on a tie, and the first faction by slug without a rating.
 */
class TimelineColourPolicyTest {
    private static final OffsetDateTime RATED = OffsetDateTime.parse("2026-12-24T10:00:00Z");
    private final TimelineColourPolicy policy = new TimelineColourPolicy();

    @Test
    void aRatedDecisionPointTakesTheFactionWithTheMostXp() {
        DecisionPoint point = DecisionPoint.builder().factions(Set.of("alpha", "beta", "gamma")).rated(RATED)
                .award(new FactionAward("alpha", 5, 5)).award(new FactionAward("beta", 9, 9))
                .award(new FactionAward("gamma", 2, 2)).build();

        assertThat(policy.colourFaction(point)).contains("beta");
    }

    @Test
    void theFirstSlugWinsATie() {
        DecisionPoint point = DecisionPoint.builder().factions(Set.of("alpha", "beta", "gamma")).rated(RATED)
                .award(new FactionAward("gamma", 7, 7)).award(new FactionAward("beta", 7, 7))
                .award(new FactionAward("alpha", 1, 1)).build();

        assertThat(policy.colourFaction(point)).contains("beta");
    }

    @Test
    void aDecisionPointWithoutRatingOrAwardsTakesItsFirstFactionBySlug() {
        DecisionPoint unrated = DecisionPoint.builder().factions(Set.of("gamma", "beta")).build();
        DecisionPoint ratedWithoutAwards = DecisionPoint.builder().factions(Set.of("gamma", "beta")).rated(RATED)
                .build();

        assertThat(policy.colourFaction(unrated)).contains("beta");
        assertThat(policy.colourFaction(ratedWithoutAwards)).contains("beta");
    }

    @Test
    void aDecisionPointWithoutFactionsHasNoColourFaction() {
        assertThat(policy.colourFaction(DecisionPoint.builder().build())).isEmpty();
    }
}
