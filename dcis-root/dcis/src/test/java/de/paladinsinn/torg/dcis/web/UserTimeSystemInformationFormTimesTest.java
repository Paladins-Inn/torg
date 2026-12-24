/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class UserTimeSystemInformationFormTimesTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private final UserTimeSystemInformationFormTimes times = new UserTimeSystemInformationFormTimes();

    @Test
    void theStartIsMidnightAndTheEndIsTheLastSecondOfTheDayInTheZoneOfTheUser() {
        var day = LocalDate.of(2026, 12, 24);

        assertThat(times.startOf(day, BERLIN)).isEqualTo(OffsetDateTime.parse("2026-12-23T23:00:00Z"));
        assertThat(times.endOf(day, BERLIN)).isEqualTo(OffsetDateTime.parse("2026-12-24T22:59:59Z"));
        assertThat(times.startOf(day, ZoneId.of("UTC"))).isEqualTo(OffsetDateTime.parse("2026-12-24T00:00:00Z"));
        assertThat(times.startOf(day, ZoneId.of("America/New_York")))
                .isEqualTo(OffsetDateTime.parse("2026-12-24T05:00:00Z"));
    }

    @Test
    void theDateOfATimestampIsTheDayInTheZoneOfTheUser() {
        var late = OffsetDateTime.parse("2026-12-24T23:30:00Z");

        assertThat(times.dateOf(late, BERLIN)).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(times.dateOf(late, ZoneId.of("UTC"))).isEqualTo(LocalDate.of(2026, 12, 24));
    }
}
