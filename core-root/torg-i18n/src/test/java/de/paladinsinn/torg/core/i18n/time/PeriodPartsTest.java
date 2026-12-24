/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import org.junit.jupiter.api.Test;

import java.time.Period;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeriodPartsTest {
    @Test
    void daysAreSplitIntoWeeksAndDaysAndYearsShowAsMonths() {
        assertThat(PeriodParts.of(Period.parse("P1Y2M17D"))).isEqualTo(new PeriodParts(14, 2, 3));
        assertThat(PeriodParts.of(Period.ofDays(14))).isEqualTo(new PeriodParts(0, 2, 0));
        assertThat(PeriodParts.of(Period.ofMonths(3))).isEqualTo(new PeriodParts(3, 0, 0));
        assertThat(PeriodParts.of(null)).isEqualTo(new PeriodParts(0, 0, 0));
    }

    @Test
    void weeksAreStoredAsSevenDays() {
        assertThat(new PeriodParts(3, 2, 1).toPeriod()).isEqualTo(Period.parse("P3M15D"));
        assertThat(PeriodParts.of(Period.parse("P2M10D")).toPeriod()).isEqualTo(Period.parse("P2M10D"));
    }

    @Test
    void overflowsAreRejected() {
        assertThatThrownBy(() -> new PeriodParts(0, Integer.MAX_VALUE, 0).toPeriod())
                .isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> PeriodParts.of(Period.ofYears(Integer.MAX_VALUE)))
                .isInstanceOf(ArithmeticException.class);
    }
}
