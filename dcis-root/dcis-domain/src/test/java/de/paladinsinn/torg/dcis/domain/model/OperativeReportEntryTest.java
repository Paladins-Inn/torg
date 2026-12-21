/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.core.domain.rules.SuccessState;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeReportEntryTest {
    @Test
    void appliesTheReportDefaults() {
        OperativeReportEntry entry = OperativeReportEntry.builder().reportName("Synthetic Report").build();

        assertThat(entry.getReportUid()).isNotNull();
        assertThat(entry.getXp()).isEqualTo(5);
        assertThat(entry.getPayment()).isEqualTo(200);
        assertThat(entry.getSuccess()).isEqualTo(SuccessState.NONE);
        assertThat(entry.getReport()).isNull();
    }

    @Test
    void equalityIsBasedOnTheReportUid() {
        UUID report = UUID.randomUUID();
        OperativeReportEntry first = OperativeReportEntry.builder().reportUid(report).xp(5).build();

        assertThat(first)
                .isEqualTo(first.toBuilder().xp(10).success(SuccessState.GOOD).build())
                .isNotEqualTo(OperativeReportEntry.builder().xp(5).build());
        assertThat(first.toString()).contains(report.toString());
    }
}
