/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time functions of the web UI: they follow the zone of the user, or the configured default zone without a
 * request.
 */
class FormDatesTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final FormDates dates = new FormDates(properties);

    {
        properties.setTimeZone(ZoneId.of("Europe/Berlin"));
    }

    @Test
    void theZoneIsTheConfiguredOne() {
        assertThat(dates.zone()).isEqualTo(ZoneId.of("Europe/Berlin"));

        properties.setTimeZone(ZoneId.of("UTC"));

        assertThat(dates.zone()).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    void theTimeFunctionsUseTheConfiguredZone() {
        assertThat(dates.time().zoneId()).isEqualTo("Europe/Berlin");
        assertThat(dates.time().startOfDay("2026-12-01").value())
                .hasValueSatisfying(start -> assertThat(start.toInstant())
                        .isEqualTo(java.time.Instant.parse("2026-11-30T23:00:00Z")));
    }

    @Test
    void theZoneOfTheGivenTimeFunctionsIsUsed() {
        FormDates utc = new FormDates(new UserTime(request -> ZoneId.of("UTC"), properties, Clock.systemUTC())
                .withZone(ZoneId.of("UTC"), java.util.Locale.UK));

        assertThat(utc.zone()).isEqualTo(ZoneId.of("UTC"));
        assertThat(utc.time().zoneId()).isEqualTo("UTC");
    }

    @Test
    void aDayStartsAtMidnightAndEndsBeforeTheNextOne() {
        ZoneId berlin = ZoneId.of("Europe/Berlin");

        assertThat(FormDates.day("2026-12-01", berlin, false).toInstant())
                .isEqualTo(OffsetDateTime.of(2026, 11, 30, 23, 0, 0, 0, ZoneOffset.UTC).toInstant());
        assertThat(FormDates.day("2026-12-01", berlin, true).toInstant())
                .isEqualTo(OffsetDateTime.of(2026, 12, 1, 22, 59, 59, 999_000_000, ZoneOffset.UTC).toInstant());
    }

    @Test
    void aBlankOrMalformedDayShowsNoFilter() {
        ZoneId berlin = ZoneId.of("Europe/Berlin");

        assertThat(FormDates.day(null, berlin, false)).isNull();
        assertThat(FormDates.day(" ", berlin, false)).isNull();
        assertThat(FormDates.day("soon", berlin, true)).isNull();
    }
}
