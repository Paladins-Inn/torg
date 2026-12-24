/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class UserTimeTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final OffsetDateTime VALUE = OffsetDateTime.parse("2026-12-14T23:30:00Z");

    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T23:30:00Z"), ZoneOffset.UTC);
    private final UserTime time = new UserTime(request -> BERLIN, properties, clock);

    @BeforeEach
    void setUp() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        LocaleContextHolder.setLocale(Locale.GERMAN);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void inARequestTheResolvedZoneAndTheLanguageOfTheRequestApply() {
        assertThat(time.zone()).isEqualTo(BERLIN);
        assertThat(time.zoneId()).isEqualTo("Europe/Berlin");
        assertThat(time.locale()).isEqualTo(Locale.GERMAN);
        assertThat(time.today()).isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void outsideARequestTheDefaultZoneApplies() {
        RequestContextHolder.resetRequestAttributes();
        assertThat(time.zone()).isEqualTo(ZoneId.of("UTC"));
        assertThat(time.today()).isEqualTo(LocalDate.of(2026, 12, 31));

        RequestContextHolder.setRequestAttributes(mock(RequestAttributes.class));
        properties.setTimeZone(TOKYO);
        assertThat(time.zone()).isEqualTo(TOKYO);
    }

    @Test
    void aFixedZoneAndLanguageWinOverTheRequest() {
        var fixed = time.withZone(TOKYO, Locale.FRENCH);

        assertThat(fixed.zone()).isEqualTo(TOKYO);
        assertThat(fixed.locale()).isEqualTo(Locale.FRENCH);
        assertThat(fixed.dateTime(VALUE)).isEqualTo("15 déc. 2026 08:30 JST");
        assertThat(time.withZone(null, null).zone()).isEqualTo(BERLIN);
        assertThat(time.withZone(null, null).locale()).isEqualTo(Locale.GERMAN);
    }

    @Test
    void formatsInTheZoneAndLanguageOfTheUser() {
        assertThat(time.date(VALUE)).isEqualTo("15.12.2026");
        assertThat(time.date(VALUE.toInstant())).isEqualTo("15.12.2026");
        assertThat(time.dateTime(VALUE)).isEqualTo("15.12.2026, 00:30 MEZ");
        assertThat(time.dateTime(VALUE.toInstant())).isEqualTo("15.12.2026, 00:30 MEZ");
        assertThat(time.dateTime(VALUE, ZoneId.of("UTC"))).isEqualTo("14.12.2026, 23:30 UTC");
        assertThat(time.period(Period.parse("P3M14D"))).isEqualTo("3 Monate, 2 Wochen");
        assertThat(time.message(new TimeInputError(TimeInputPart.HOUR, TimeInputError.HOUR_REQUIRED)))
                .isEqualTo("Wähle eine Stunde.");
    }

    @Test
    void formFieldsUseTheZoneOfTheUser() {
        assertThat(time.dateField(VALUE)).isEqualTo("2026-12-15");
        assertThat(time.fields(VALUE)).isEqualTo(new DateTimeFields("2026-12-15", "00", "30", "Europe/Berlin"));
        assertThat(time.fields(VALUE, TOKYO)).isEqualTo(new DateTimeFields("2026-12-15", "08", "30", "Asia/Tokyo"));
        assertThat(time.startOfDay("2026-12-15").value()).contains(OffsetDateTime.parse("2026-12-14T23:00:00Z"));
        assertThat(time.endOfDay("2026-12-15").value()).contains(OffsetDateTime.parse("2026-12-15T22:59:59Z"));
        assertThat(time.parseDateTime("2026-12-15", "10", "15", "Asia/Tokyo").value())
                .contains(ZonedDateTime.of(2026, 12, 15, 10, 15, 0, 0, TOKYO));
        assertThat(time.parsePeriod("1", "1", "1").value()).contains(Period.parse("P1M8D"));
    }

    @Test
    void theZoneOptionsIncludeTheZoneOfTheUserAndUseTheClock() {
        var legacy = new UserTime(request -> ZoneId.of("US/Eastern"), properties, clock);

        assertThat(legacy.zoneOptions()).extracting(TimeZoneOption::id).contains("US/Eastern", "UTC");
        assertThat(time.zoneOptions()).filteredOn(option -> option.id().equals("Europe/Berlin"))
                .extracting(TimeZoneOption::label)
                .containsExactly("Europe/Berlin – Mitteleuropäische Zeit (UTC+01:00)");
    }
}
