/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class TimeZonesTest {
    private static final Instant WINTER = Instant.parse("2026-12-14T12:00:00Z");
    private static final Instant SUMMER = Instant.parse("2026-07-14T12:00:00Z");

    @Test
    void knownRegionIdsAreAccepted() {
        assertThat(TimeZones.parse("Europe/Berlin")).contains(ZoneId.of("Europe/Berlin"));
        assertThat(TimeZones.parse(" America/New_York ")).contains(ZoneId.of("America/New_York"));
        assertThat(TimeZones.parse("UTC")).contains(ZoneId.of("UTC"));
        assertThat(TimeZones.parse("Etc/UTC")).contains(ZoneId.of("Etc/UTC"));
    }

    @Test
    void unknownBlankOffsetAndNullIdsAreIgnored() {
        assertThat(TimeZones.parse(null)).isEmpty();
        assertThat(TimeZones.parse("")).isEmpty();
        assertThat(TimeZones.parse("Mars/Olympus_Mons")).isEmpty();
        assertThat(TimeZones.parse("+02:00")).isEmpty();
        assertThat(TimeZones.parse("CET ; drop")).isEmpty();
    }

    @Test
    void theOptionsHoldUtcAndTheRegionsSortedById() {
        var options = TimeZones.options(WINTER, Locale.UK, null);

        assertThat(options).extracting(TimeZoneOption::id)
                .contains("UTC", "Europe/Berlin", "America/New_York", "Asia/Kolkata", "Pacific/Auckland")
                .doesNotContain("US/Eastern", "Etc/GMT+5", "GMT", "Zulu")
                .isSortedAccordingTo(Comparator.naturalOrder());
        assertThat(options).filteredOn(option -> option.id().equals("Europe/Berlin"))
                .extracting(TimeZoneOption::label)
                .containsExactly("Europe/Berlin – Central European Time (UTC+01:00)");
        assertThat(options).filteredOn(option -> option.id().equals("UTC"))
                .extracting(TimeZoneOption::label)
                .containsExactly("UTC – Coordinated Universal Time (UTC+00:00)");
    }

    @Test
    void theSelectedZoneIsAddedIfTheListLacksIt() {
        assertThat(TimeZones.options(WINTER, Locale.UK, ZoneId.of("US/Eastern")))
                .extracting(TimeZoneOption::id).contains("US/Eastern");
        assertThat(TimeZones.options(WINTER, Locale.UK, ZoneId.of("Europe/Berlin")))
                .extracting(TimeZoneOption::id).containsOnlyOnce("Europe/Berlin");
    }

    @Test
    void labelsShowTheOffsetOfTheInstantAndTheLocalisedName() {
        var newYork = ZoneId.of("America/New_York");
        assertThat(TimeZones.label(newYork, WINTER, Locale.UK))
                .isEqualTo("America/New York – Eastern Time (UTC-05:00)");
        assertThat(TimeZones.label(newYork, SUMMER, Locale.UK))
                .isEqualTo("America/New York – Eastern Time (UTC-04:00)");
        assertThat(TimeZones.label(ZoneId.of("Europe/Berlin"), SUMMER, Locale.GERMAN))
                .isEqualTo("Europe/Berlin – Mitteleuropäische Zeit (UTC+02:00)");
        assertThat(TimeZones.label(ZoneId.of("Asia/Kolkata"), WINTER, Locale.forLanguageTag("es-ES")))
                .isEqualTo("Asia/Kolkata – hora de Calcuta (UTC+05:30)");
    }

    @Test
    void utilityClassCanBeInstantiatedReflectivelyOnlyForCoverage() throws Exception {
        var constructor = TimeZones.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
