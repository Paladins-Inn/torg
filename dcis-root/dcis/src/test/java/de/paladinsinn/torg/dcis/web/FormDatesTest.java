/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The conversion between the values of the date and date-time fields and the stored timestamps, in the time zone of
 * the UI or a given zone.
 */
class FormDatesTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final FormDates dates = new FormDates(properties);

    @Test
    void blankAndMissingValuesGiveNothing() {
        assertThat(dates.parse(null)).isEmpty();
        assertThat(dates.parse("")).isEmpty();
        assertThat(dates.parse("   ")).isEmpty();
    }

    @Test
    void aValidValueIsReadInTheZoneOfTheUi() {
        assertThat(dates.parse("2026-03-14T19:30").map(OffsetDateTime::toInstant))
                .contains(OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC).toInstant());
        assertThat(dates.parse(" 2026-07-01T12:00 ").map(OffsetDateTime::toInstant))
                .contains(OffsetDateTime.of(2026, 7, 1, 10, 0, 0, 0, ZoneOffset.UTC).toInstant());
    }

    @Test
    void anInvalidValueGivesNothing() {
        assertThat(dates.parse("tomorrow")).isEmpty();
        assertThat(dates.parse("2026-13-40T99:99")).isEmpty();
    }

    @Test
    void aTimestampIsShownInTheZoneOfTheUi() {
        assertThat(dates.format(OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC)))
                .isEqualTo("2026-03-14T19:30");
        assertThat(dates.format(null)).isEmpty();
    }

    @Test
    void theZoneIsTheConfiguredOne() {
        assertThat(dates.zone()).isEqualTo(ZoneId.of("Europe/Berlin"));

        properties.setTimeZone(ZoneId.of("UTC"));

        assertThat(dates.zone()).isEqualTo(ZoneId.of("UTC"));
        assertThat(dates.format(OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC)))
                .isEqualTo("2026-03-14T18:30");
        assertThat(dates.parse("2026-03-14T18:30"))
                .contains(OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC));
    }

    @Test
    void anInstantIsShownInTheZoneOfThePages() {
        assertThat(FormDates.format(OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC), BERLIN))
                .isEqualTo("2026-12-01T11:30");
    }

    @Test
    void noInstantIsShownAsEmptyInput() {
        assertThat(FormDates.format(null, BERLIN)).isEmpty();
    }

    @Test
    void anInputIsReadInTheZoneOfThePages() {
        assertThat(FormDates.parse(" 2026-12-01T11:30 ", BERLIN).toInstant())
                .isEqualTo(OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC).toInstant());
    }

    @Test
    void aMalformedInputIsRejected() {
        assertThatThrownBy(() -> FormDates.parse("tomorrow", BERLIN)).isInstanceOf(DateTimeParseException.class);
    }

    @Test
    void aDayStartsAtMidnightAndEndsBeforeTheNextOne() {
        assertThat(FormDates.day("2026-12-01", BERLIN, false).toInstant())
                .isEqualTo(OffsetDateTime.of(2026, 11, 30, 23, 0, 0, 0, ZoneOffset.UTC).toInstant());
        assertThat(FormDates.day("2026-12-01", BERLIN, true).toInstant())
                .isEqualTo(OffsetDateTime.of(2026, 12, 1, 22, 59, 59, 999_000_000, ZoneOffset.UTC).toInstant());
    }

    @Test
    void aBlankOrMalformedDayShowsNoFilter() {
        assertThat(FormDates.day(null, BERLIN, false)).isNull();
        assertThat(FormDates.day(" ", BERLIN, false)).isNull();
        assertThat(FormDates.day("soon", BERLIN, true)).isNull();
    }

    @Test
    void aFilterBoundIsShownAsDay() {
        assertThat(FormDates.dayOf(OffsetDateTime.of(2026, 12, 1, 23, 30, 0, 0, ZoneOffset.UTC), BERLIN))
                .isEqualTo("2026-12-02");
        assertThat(FormDates.dayOf(null, BERLIN)).isNull();
    }
}
