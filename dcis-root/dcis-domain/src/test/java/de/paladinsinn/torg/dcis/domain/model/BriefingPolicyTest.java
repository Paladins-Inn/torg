/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BriefingPolicyTest {
    private final BriefingPolicy policy = new BriefingPolicy();

    @Test
    void aCompleteBriefingIsValid() {
        assertThat(policy.violationsOf(BriefingTest.draft().toBuilder().commander(BriefingTest.COMMANDER).build()))
                .isEmpty();
    }

    @Test
    void aBriefingWithoutCommanderBelongsToTheOrganisationAndIsValid() {
        assertThat(policy.violationsOf(BriefingTest.draft())).isEmpty();
    }

    @Test
    void missingDataIsReported() {
        assertThat(policy.violationsOf(Briefing.builder().build())).containsExactly(
                Violation.of("mission", Violation.REQUIRED),
                Violation.of("faction", Violation.REQUIRED),
                Violation.of("date", Violation.REQUIRED),
                Violation.of("location", Violation.REQUIRED));
        assertThat(policy.violationsOf(BriefingTest.draft().toBuilder().faction(" ").location(" ")
                .build())).containsExactly(
                Violation.of("faction", Violation.REQUIRED),
                Violation.of("location", Violation.REQUIRED));
    }

    @Test
    void theLocationHasAtMostTwoHundredCharacters() {
        Briefing briefing = BriefingTest.draft().toBuilder().commander(BriefingTest.COMMANDER).build();

        assertThat(policy.violationsOf(briefing.toBuilder().location("l".repeat(201)).build()))
                .containsExactly(Violation.of("location", Violation.LENGTH, 1, 200));
        assertThat(policy.violationsOf(briefing.toBuilder().location("l".repeat(200)).build())).isEmpty();
    }

    @Test
    void aBriefingSeeksOneToNinetyNineOperativesAndReservesAtMostAllOfThem() {
        Briefing briefing = BriefingTest.draft();

        assertThat(policy.violationsOf(briefing.toBuilder().maxOperatives(0).build()))
                .containsExactly(Violation.of("maxOperatives", Violation.RANGE, 1, 99));
        assertThat(policy.violationsOf(briefing.toBuilder().maxOperatives(100).reservedPlaces(-1).build()))
                .containsExactly(Violation.of("maxOperatives", Violation.RANGE, 1, 99));
        assertThat(policy.violationsOf(briefing.toBuilder().maxOperatives(1).build())).isEmpty();
        assertThat(policy.violationsOf(briefing.toBuilder().maxOperatives(99).reservedPlaces(99).build())).isEmpty();
        assertThat(policy.violationsOf(briefing.toBuilder().reservedPlaces(-1).build()))
                .containsExactly(Violation.of("reservedPlaces", Violation.RANGE, 0, 5));
        assertThat(policy.violationsOf(briefing.toBuilder().maxOperatives(4).reservedPlaces(5).build()))
                .containsExactly(Violation.of("reservedPlaces", Violation.RANGE, 0, 4));
    }
}
