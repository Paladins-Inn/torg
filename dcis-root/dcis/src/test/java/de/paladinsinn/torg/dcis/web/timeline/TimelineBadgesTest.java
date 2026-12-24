/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.timeline;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The faction badges of an entry of the timeline (ADR-062): each distinct logo once, with the names of all its
 * factions, and a text badge for each faction without a logo.
 */
class TimelineBadgesTest {
    private static final String COSM = "/themes/dcis/icons/cosm_core_earth.webp";

    @Test
    void twoFactionsWithTheSameCosmLogoShareOneBadge() {
        List<TimelineBadges.Badge> badges = TimelineBadges.of(List.of(new TimelineBadges.Look("Alpha", COSM),
                new TimelineBadges.Look("Beta", COSM)));

        assertThat(badges).containsExactly(new TimelineBadges.Badge(COSM, List.of("Alpha", "Beta")));
    }

    @Test
    void ownLogosGiveSeparateBadges() {
        List<TimelineBadges.Badge> badges = TimelineBadges.of(List.of(new TimelineBadges.Look("Alpha", "/images/a"),
                new TimelineBadges.Look("Beta", "/images/b")));

        assertThat(badges).containsExactly(new TimelineBadges.Badge("/images/a", List.of("Alpha")),
                new TimelineBadges.Badge("/images/b", List.of("Beta")));
    }

    @Test
    void aMixKeepsTheOrderOfTheFirstFactionOfEachLogo() {
        List<TimelineBadges.Badge> badges = TimelineBadges.of(List.of(new TimelineBadges.Look("Alpha", COSM),
                new TimelineBadges.Look("Beta", "/images/b"), new TimelineBadges.Look("Gamma", COSM),
                new TimelineBadges.Look("Delta", null)));

        assertThat(badges).containsExactly(new TimelineBadges.Badge(COSM, List.of("Alpha", "Gamma")),
                new TimelineBadges.Badge("/images/b", List.of("Beta")),
                new TimelineBadges.Badge(null, List.of("Delta")));
    }

    @Test
    void factionsWithoutALogoAreTextBadgesOfTheirOwnEvenWithTheSameName() {
        List<TimelineBadges.Badge> badges = TimelineBadges.of(List.of(new TimelineBadges.Look("Same", null),
                new TimelineBadges.Look("Same", null)));

        assertThat(badges).hasSize(2).allSatisfy(badge -> assertThat(badge.logoUrl()).isNull());
    }
}
