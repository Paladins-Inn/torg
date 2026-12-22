/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportPolicyTest {
    private static final UUID ALPHA = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private final ReportPolicy policy = new ReportPolicy();

    @Test
    void aCompleteReportIsValid() {
        assertThat(policy.violationsOf(ReportTest.draft().toBuilder().commander(ReportTest.COMMANDER)
                .member(OperativeReportDebrief.tentative(ALPHA))
                .member(OperativeReportDebrief.tentative(UUID.randomUUID()).withDebrief("d".repeat(5000), null))
                .build())).isEmpty();
    }

    @Test
    void missingDataIsReported() {
        assertThat(policy.violationsOf(Report.builder().build())).containsExactly(
                Violation.of("name", Violation.REQUIRED),
                Violation.of("faction", Violation.REQUIRED),
                Violation.of("date", Violation.REQUIRED),
                Violation.of("success", Violation.REQUIRED));
        assertThat(policy.violationsOf(ReportTest.draft().toBuilder().name(" ").faction(" ").build()))
                .containsExactly(
                        Violation.of("name", Violation.REQUIRED),
                        Violation.of("faction", Violation.REQUIRED));
    }

    @Test
    void aReportWithoutCommanderBelongsToTheOrganisationAndIsValid() {
        assertThat(policy.violationsOf(ReportTest.draft())).isEmpty();
    }

    @Test
    void tooLongTextsAreReported() {
        Report report = ReportTest.draft().toBuilder().commander(ReportTest.COMMANDER).name("n".repeat(101))
                .member(OperativeReportDebrief.tentative(ALPHA).withDebrief("d".repeat(5001), ReportSuccess.GOOD))
                .build();

        assertThat(policy.violationsOf(report)).containsExactly(
                Violation.of("name", Violation.LENGTH, 1, 100),
                Violation.of("team[" + ALPHA + "].description", Violation.LENGTH, 1, 5000));
    }
}
