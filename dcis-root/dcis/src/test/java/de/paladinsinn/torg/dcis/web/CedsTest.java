/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** No time zone moves a Core Earth Date (ADR-062). */
class CedsTest {
    private static final UserTime TIME = FormDates.configured(new TorgI18nProperties());

    @ParameterizedTest
    @ValueSource(strings = {"Pacific/Kiritimati", "Pacific/Pago_Pago", "America/Santiago", "UTC"})
    void theDayIsTheSameInEveryZone(final String zone) {
        assertThat(Ceds.label(TIME.withZone(ZoneId.of(zone), Locale.UK), LocalDate.of(2018, 3, 31))).contains("31")
                .contains("2018");
    }

    @Test
    void aMissingDayStaysMissing() {
        assertThat(Ceds.label(TIME, null)).isNull();
        assertThat(Ceds.field(null)).isNull();
        assertThat(Ceds.field(LocalDate.of(2018, 3, 31))).isEqualTo("2018-03-31");
    }
}
