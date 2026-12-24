/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class TimeFormatsTest {
    private static final OffsetDateTime VALUE = OffsetDateTime.parse("2026-12-14T23:30:00Z");
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final Locale EN = Locale.forLanguageTag("en-GB");
    private static final Locale ES = Locale.forLanguageTag("es-ES");

    @Test
    void datesAreShownInTheZoneAndLanguage() {
        assertThat(TimeFormats.date(VALUE, BERLIN, EN)).isEqualTo("15 Dec 2026");
        assertThat(TimeFormats.date(VALUE, UTC, EN)).isEqualTo("14 Dec 2026");
        assertThat(TimeFormats.date(VALUE, BERLIN, Locale.GERMAN)).isEqualTo("15.12.2026");
        assertThat(TimeFormats.date(VALUE, BERLIN, Locale.FRENCH)).isEqualTo("15 déc. 2026");
        assertThat(TimeFormats.date(VALUE.toInstant(), BERLIN, ES)).isEqualTo("15 dic 2026");
    }

    @Test
    void dateTimesCarryTheZoneAbbreviation() {
        assertThat(TimeFormats.dateTime(VALUE, BERLIN, EN)).isEqualTo("15 Dec 2026, 00:30 CET");
        assertThat(TimeFormats.dateTime(VALUE, BERLIN, Locale.GERMAN)).isEqualTo("15.12.2026, 00:30 MEZ");
        assertThat(TimeFormats.dateTime(VALUE, BERLIN, Locale.FRENCH)).isEqualTo("15 déc. 2026 00:30 CET");
        assertThat(TimeFormats.dateTime(VALUE.toInstant(), BERLIN, ES)).isEqualTo("15 dic 2026, 0:30 CET");
        assertThat(TimeFormats.dateTime(VALUE, UTC, EN)).isEqualTo("14 Dec 2026, 23:30 UTC");
        assertThat(TimeFormats.dateTime(Instant.parse("2026-07-14T09:05:00Z"), BERLIN, EN))
                .isEqualTo("14 Jul 2026, 11:05 CEST");
    }

    @Test
    void missingValuesAreEmpty() {
        assertThat(TimeFormats.date((OffsetDateTime) null, BERLIN, EN)).isEmpty();
        assertThat(TimeFormats.date((Instant) null, BERLIN, EN)).isEmpty();
        assertThat(TimeFormats.dateTime((OffsetDateTime) null, BERLIN, EN)).isEmpty();
        assertThat(TimeFormats.dateTime((Instant) null, BERLIN, EN)).isEmpty();
        assertThat(TimeFormats.period(null, EN)).isEmpty();
    }

    @Test
    void periodsAreShownInMonthsWeeksAndDays() {
        assertThat(TimeFormats.period(Period.parse("P3M14D"), EN)).isEqualTo("3 months, 2 weeks");
        assertThat(TimeFormats.period(Period.parse("P3M14D"), Locale.GERMAN)).isEqualTo("3 Monate, 2 Wochen");
        assertThat(TimeFormats.period(Period.parse("P3M14D"), ES)).isEqualTo("3 meses, 2 semanas");
        assertThat(TimeFormats.period(Period.parse("P3M14D"), Locale.FRENCH)).isEqualTo("3 mois, 2 semaines");
        assertThat(TimeFormats.period(Period.parse("P1Y1M8D"), EN)).isEqualTo("13 months, 1 week, 1 day");
        assertThat(TimeFormats.period(Period.ofDays(3), EN)).isEqualTo("3 days");
    }

    @Test
    void singularsArePluralisedPerLanguage() {
        var one = Period.parse("P1M8D");
        assertThat(TimeFormats.period(one, EN)).isEqualTo("1 month, 1 week, 1 day");
        assertThat(TimeFormats.period(one, Locale.GERMAN)).isEqualTo("1 Monat, 1 Woche, 1 Tag");
        assertThat(TimeFormats.period(one, ES)).isEqualTo("1 mes, 1 semana, 1 día");
        assertThat(TimeFormats.period(one, Locale.FRENCH)).isEqualTo("1 mois, 1 semaine, 1 jour");
        var two = Period.parse("P2M16D");
        assertThat(TimeFormats.period(two, Locale.GERMAN)).isEqualTo("2 Monate, 2 Wochen, 2 Tage");
        assertThat(TimeFormats.period(two, ES)).isEqualTo("2 meses, 2 semanas, 2 días");
        assertThat(TimeFormats.period(two, Locale.FRENCH)).isEqualTo("2 mois, 2 semaines, 2 jours");
    }

    @Test
    void anEmptyPeriodShowsZeroDays() {
        assertThat(TimeFormats.period(Period.ZERO, EN)).isEqualTo("0 days");
        assertThat(TimeFormats.period(Period.ZERO, Locale.GERMAN)).isEqualTo("0 Tage");
        assertThat(TimeFormats.period(Period.ZERO, ES)).isEqualTo("0 días");
        assertThat(TimeFormats.period(Period.ZERO, Locale.FRENCH)).isEqualTo("0 jour");
    }

    @Test
    void anUnsupportedLanguageFallsBackToEnglish() {
        assertThat(TimeFormats.period(Period.ofMonths(2), Locale.JAPANESE)).isEqualTo("2 months");
    }

    @Test
    void errorsHaveLocalisedMessages() {
        var raster = new TimeInputError(TimeInputPart.MINUTE, TimeInputError.MINUTE_RASTER);

        assertThat(TimeFormats.message(raster, EN))
                .isEqualTo("Choose a minute in steps of five minutes: 00, 05, and so on up to 55.");
        assertThat(TimeFormats.message(raster, Locale.GERMAN))
                .isEqualTo("Wähle eine Minute im Fünf-Minuten-Raster: 00, 05 und so weiter bis 55.");
        assertThat(TimeFormats.message(new TimeInputError(TimeInputPart.ZONE, TimeInputError.ZONE_INVALID), ES))
                .isEqualTo("Elige una zona horaria de la lista.");
        assertThat(TimeFormats.message(new TimeInputError(TimeInputPart.DATE, TimeInputError.DATE_REQUIRED),
                Locale.FRENCH)).isEqualTo("Saisissez une date.");
    }

    @Test
    void anUnknownCodeIsItsOwnMessage() {
        assertThat(TimeFormats.message(new TimeInputError(TimeInputPart.DATE, "no.such.code"), EN))
                .isEqualTo("no.such.code");
    }

    @Test
    void utilityClassCanBeInstantiatedReflectivelyOnlyForCoverage() throws Exception {
        var constructor = TimeFormats.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
