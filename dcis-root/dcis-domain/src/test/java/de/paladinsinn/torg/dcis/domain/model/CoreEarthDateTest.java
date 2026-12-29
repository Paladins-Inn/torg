/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.dcis.domain.event.CampaignObjectsRepeated;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The Core Earth Date (CED) of the data objects (ADR-062): the preset, a change, and a change without a CED. */
class CoreEarthDateTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T08:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate PRESET = LocalDate.of(2017, 4, 2);
    private static final LocalDate OWN = LocalDate.of(2018, 3, 31);

    @Test
    void mission() {
        Mission without = Mission.builder().build();
        Mission with = Mission.builder().ced(OWN).build();

        assertThat(without.withCedOr(PRESET).getCed()).isEqualTo(PRESET);
        assertThat(with.withCedOr(PRESET)).isSameAs(with);
        assertThat(with.withDetailsOf(without, CLOCK).getCed()).as("a change without a CED keeps it").isEqualTo(OWN);
        assertThat(without.withDetailsOf(with, CLOCK).getCed()).isEqualTo(OWN);
    }

    @Test
    void briefing() {
        Briefing without = Briefing.builder().build();
        Briefing with = Briefing.builder().ced(OWN).build();

        assertThat(without.withCedOr(PRESET).getCed()).isEqualTo(PRESET);
        assertThat(with.withCedOr(PRESET)).isSameAs(with);
        assertThat(with.withDetailsOf(without, CLOCK).getCed()).as("a change without a CED keeps it").isEqualTo(OWN);
        assertThat(without.withDetailsOf(with, CLOCK).getCed()).isEqualTo(OWN);
    }

    @Test
    void debrief() {
        Debrief without = Debrief.builder().build();
        Debrief with = Debrief.builder().ced(OWN).build();

        assertThat(without.withCedOr(PRESET).getCed()).isEqualTo(PRESET);
        assertThat(with.withCedOr(PRESET)).isSameAs(with);
        assertThat(with.withDetailsOf(without, CLOCK).getCed()).as("a change without a CED keeps it").isEqualTo(OWN);
        assertThat(without.withDetailsOf(with, CLOCK).getCed()).isEqualTo(OWN);
    }

    @Test
    void report() {
        Report without = Report.builder().build();
        Report with = Report.builder().ced(OWN).build();

        assertThat(without.withCedOr(PRESET).getCed()).isEqualTo(PRESET);
        assertThat(with.withCedOr(PRESET)).isSameAs(with);
        assertThat(with.withDetailsOf(without, CLOCK).getCed()).as("a change without a CED keeps it").isEqualTo(OWN);
        assertThat(without.withDetailsOf(with, CLOCK).getCed()).isEqualTo(OWN);
    }

    @Test
    void noteToOperatives() {
        NoteToOperatives without = NoteToOperatives.builder().build();
        NoteToOperatives with = NoteToOperatives.builder().ced(OWN).build();

        assertThat(without.withCedOr(PRESET).getCed()).isEqualTo(PRESET);
        assertThat(with.withCedOr(PRESET)).isSameAs(with);
        assertThat(with.withDetailsOf(without, CLOCK).getCed()).as("a change without a CED keeps it").isEqualTo(OWN);
        assertThat(without.withDetailsOf(with, CLOCK).getCed()).isEqualTo(OWN);
    }

    @Test
    void decisionPoint() {
        DecisionPoint without = DecisionPoint.builder().build();
        DecisionPoint with = DecisionPoint.builder().ced(OWN).build();

        assertThat(without.withCedOr(PRESET).getCed()).isEqualTo(PRESET);
        assertThat(with.withCedOr(PRESET)).isSameAs(with);
        assertThat(with.withDetailsOf(without, CLOCK).getCed()).as("a change without a CED keeps it").isEqualTo(OWN);
        assertThat(without.withDetailsOf(with, CLOCK).getCed()).isEqualTo(OWN);
    }

    @Test
    void theRepetitionNamesTheNumberOfTheObjects() {
        UUID admin = new UUID(0, 1);

        assertThat(new CampaignObjectsRepeated(7, admin)).satisfies(event -> {
            assertThat(event.objects()).isEqualTo(7);
            assertThat(event.actor()).isEqualTo(admin);
        });
    }
}
