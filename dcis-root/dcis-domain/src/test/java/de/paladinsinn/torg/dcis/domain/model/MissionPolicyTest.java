/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Period;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MissionPolicyTest {
    private final MissionPolicy policy = new MissionPolicy();

    @Test
    void aCompleteMissionIsValid() {
        assertThat(policy.violationsOf(MissionTest.draft())).isEmpty();
        assertThat(policy.violationsOf(MissionTest.draft().toBuilder()
                .driveThruUrl("https://www.drivethrurpg.com/product/1").build())).isEmpty();
    }

    @Test
    void missingDataIsReported() {
        Mission empty = Mission.builder().period(null).build();

        assertThat(policy.violationsOf(empty)).containsExactly(
                Violation.of("name", Violation.REQUIRED),
                Violation.of("description", Violation.REQUIRED),
                Violation.of("successCriteria", Violation.REQUIRED),
                Violation.of("goodSuccessCriteria", Violation.REQUIRED),
                Violation.of("outstandingSuccessCriteria", Violation.REQUIRED),
                Violation.of("start", Violation.REQUIRED),
                Violation.of("period", Violation.REQUIRED),
                Violation.of("factions", Violation.REQUIRED));
        assertThat(policy.violationsOf(MissionTest.draft().toBuilder().name(" ").description(" ").build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED),
                        Violation.of("description", Violation.REQUIRED));
    }

    @Test
    void tooLongTextsAreReported() {
        Mission mission = MissionTest.draft().toBuilder()
                .name("n".repeat(MissionPolicy.NAME_MAX_LENGTH + 1))
                .description("d".repeat(MissionPolicy.TEXT_MAX_LENGTH + 1))
                .build();

        assertThat(policy.violationsOf(mission)).containsExactly(
                Violation.of("name", Violation.LENGTH, 1, 100),
                Violation.of("description", Violation.LENGTH, 1, 5000));
        assertThat(policy.violationsOf(MissionTest.draft().toBuilder()
                .name("n".repeat(MissionPolicy.NAME_MAX_LENGTH))
                .description("d".repeat(MissionPolicy.TEXT_MAX_LENGTH)).build())).isEmpty();
    }

    @Test
    void thePeriodMustBePositive() {
        assertThat(policy.violationsOf(MissionTest.draft().toBuilder().period(Period.ZERO).build()))
                .containsExactly(Violation.of("period", Violation.PERIOD));
        assertThat(policy.violationsOf(MissionTest.draft().toBuilder().period(Period.ofDays(-1)).build()))
                .containsExactly(Violation.of("period", Violation.PERIOD));
        assertThat(policy.violationsOf(MissionTest.draft().toBuilder().period(Period.ofDays(1)).build())).isEmpty();
    }

    @Test
    void theDriveThruUrlIsAnHttpsUrl() {
        for (String url : new String[] {"http://www.drivethrurpg.com/x", "https://", "https://a b",
                "https://" + "x".repeat(MissionPolicy.URL_MAX_LENGTH)}) {
            assertThat(policy.violationsOf(MissionTest.draft().toBuilder().driveThruUrl(url).build()))
                    .as(url).containsExactly(Violation.of("driveThruUrl", Violation.URL));
        }
    }

    @Test
    void everyFactionIsASlug() {
        Mission mission = MissionTest.draft().toBuilder().clearFactions().factions(Set.of("syn-faction", "Not A Slug"))
                .build();

        assertThat(policy.violationsOf(mission))
                .containsExactly(Violation.of("factions", Violation.PATTERN, FactionSlug.PATTERN));
    }
}
