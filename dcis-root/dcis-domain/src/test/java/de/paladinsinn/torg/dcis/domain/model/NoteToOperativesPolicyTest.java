/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Period;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class NoteToOperativesPolicyTest {
    private final NoteToOperativesPolicy policy = new NoteToOperativesPolicy();

    @Test
    void aCompleteNoteIsValid() {
        assertThat(policy.violationsOf(NoteToOperativesTest.draft())).isEmpty();
        assertThat(policy.violationsOf(NoteToOperativesTest.draft().toBuilder().internalNote(null).clearFactions()
                .build())).isEmpty();
    }

    @Test
    void missingDataIsReported() {
        assertThat(policy.violationsOf(NoteToOperatives.builder().period(null).build())).containsExactly(
                Violation.of("name", Violation.REQUIRED),
                Violation.of("description", Violation.REQUIRED),
                Violation.of("publishDate", Violation.REQUIRED),
                Violation.of("start", Violation.REQUIRED),
                Violation.of("period", Violation.REQUIRED));
        assertThat(policy.violationsOf(NoteToOperativesTest.draft().toBuilder().name(" ").description(" ").build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED),
                        Violation.of("description", Violation.REQUIRED));
    }

    @Test
    void tooLongTextsANonPositivePeriodAndInvalidFactionsAreReported() {
        NoteToOperatives note = NoteToOperativesTest.draft().toBuilder()
                .name("n".repeat(101))
                .description("d".repeat(5001))
                .internalNote("i".repeat(5001))
                .period(Period.ZERO)
                .clearFactions()
                .factions(Set.of("Not A Slug"))
                .build();

        assertThat(policy.violationsOf(note)).containsExactly(
                Violation.of("name", Violation.LENGTH, 1, 100),
                Violation.of("description", Violation.LENGTH, 1, 5000),
                Violation.of("internalNote", Violation.LENGTH, 0, 5000),
                Violation.of("period", Violation.PERIOD),
                Violation.of("factions", Violation.PATTERN, FactionSlug.PATTERN));
        assertThat(policy.violationsOf(NoteToOperativesTest.draft().toBuilder().period(Period.ofDays(-1)).build()))
                .containsExactly(Violation.of("period", Violation.PERIOD));
    }
}
