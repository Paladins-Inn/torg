/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import org.junit.jupiter.api.Test;

import java.time.Period;
import java.time.format.DateTimeParseException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeriodMappingTest {
    @Test
    void parsesTheIsoText() {
        assertThat(PeriodMapping.toPeriod("P3M")).isEqualTo(Period.ofMonths(3));
        assertThat(PeriodMapping.toPeriod("P1Y2M3D")).isEqualTo(Period.of(1, 2, 3));
    }

    @Test
    void writesTheIsoText() {
        assertThat(PeriodMapping.toText(Period.ofMonths(3))).isEqualTo("P3M");
        assertThat(PeriodMapping.toText(Period.ofWeeks(2))).isEqualTo("P14D");
    }

    @Test
    void roundTripsThePeriod() {
        Period period = Period.of(0, 2, 14);

        assertThat(PeriodMapping.toPeriod(PeriodMapping.toText(period))).isEqualTo(period);
    }

    @Test
    void keepsAMissingValueMissing() {
        assertThat(PeriodMapping.toPeriod(null)).isNull();
        assertThat(PeriodMapping.toText(null)).isNull();
    }

    @Test
    void rejectsTextThatIsNoPeriod() {
        assertThatThrownBy(() -> PeriodMapping.toPeriod("three months")).isInstanceOf(DateTimeParseException.class);
    }
}
