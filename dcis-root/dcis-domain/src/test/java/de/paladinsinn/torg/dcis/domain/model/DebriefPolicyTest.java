/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DebriefPolicyTest {
    private static final UUID BRIEFING = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID ALPHA = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private final DebriefPolicy policy = new DebriefPolicy();

    @Test
    void aCompleteDebriefIsValid() {
        assertThat(policy.violationsOf(DebriefTest.draft().toBuilder().briefing(BRIEFING).build())).isEmpty();
    }

    @Test
    void aFailedDebriefWithAFailedOperativeIsValid() {
        Debrief failed = DebriefTest.draft().toBuilder().briefing(BRIEFING).success(OutcomeLevel.FAILED)
                .clearTeam().operativeDebrief(DebriefTest.entry(UUID.randomUUID(), OutcomeLevel.FAILED)).build();

        assertThat(policy.violationsOf(failed)).isEmpty();
    }

    @Test
    void missingDataIsReported() {
        Debrief debrief = Debrief.builder()
                .description(" ")
                .operativeDebrief(OperativeDebrief.builder().build())
                .build();

        assertThat(policy.violationsOf(debrief)).containsExactly(
                Violation.of("briefing", Violation.REQUIRED),
                Violation.of("success", Violation.REQUIRED),
                Violation.of("description", Violation.REQUIRED),
                Violation.of("team[null].operative", Violation.REQUIRED),
                Violation.of("team[null].success", Violation.REQUIRED),
                Violation.of("team[null].description", Violation.REQUIRED));
    }

    @Test
    void tooLongDescriptionsAreReported() {
        String tooLong = "d".repeat(DebriefPolicy.TEXT_MAX_LENGTH + 1);
        Debrief debrief = DebriefTest.draft().toBuilder()
                .briefing(BRIEFING)
                .description(tooLong)
                .clearTeam()
                .operativeDebrief(OperativeDebrief.builder().operative(ALPHA).success(OutcomeLevel.SUCCESS)
                        .description(tooLong).build())
                .build();

        assertThat(policy.violationsOf(debrief)).containsExactly(
                Violation.of("description", Violation.LENGTH, 1, 5000),
                Violation.of("team[" + ALPHA + "].description", Violation.LENGTH, 1, 5000));
    }
}
