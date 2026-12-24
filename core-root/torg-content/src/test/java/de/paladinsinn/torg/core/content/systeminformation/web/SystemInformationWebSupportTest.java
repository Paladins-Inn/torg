/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class SystemInformationWebSupportTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private final DateOnlySystemInformationFormTimes times = new DateOnlySystemInformationFormTimes();

    @Test
    void aDayStartsAtMidnightAndEndsAtTheLastSecondInTheZone() {
        var day = LocalDate.parse("2026-07-01");

        assertThat(times.startOf(day, BERLIN)).isEqualTo(OffsetDateTime.parse("2026-07-01T00:00:00+02:00"));
        assertThat(times.endOf(day, BERLIN)).isEqualTo(OffsetDateTime.parse("2026-07-01T23:59:59+02:00"));
        assertThat(times.dateOf(OffsetDateTime.parse("2026-06-30T22:30:00Z"), BERLIN)).isEqualTo(day);
    }

    @Test
    void theBundlesAreCompleteInAllFourLanguages() {
        assertThat(ResourceBundleCompleteness.problems(SystemInformationTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.forLanguageTag("es"), Locale.FRENCH), List.of())).isEmpty();
    }

    @Test
    void theTextsFollowTheLanguageAndFallBackToEnglish() {
        assertThat(SystemInformationTexts.forLocale(Locale.GERMAN).apply("system-information.menu"))
                .isEqualTo("Systeminformation");
        assertThat(SystemInformationTexts.forLocale(Locale.forLanguageTag("es-ES")).apply("system-information.menu"))
                .isEqualTo("Información del sistema");
        assertThat(SystemInformationTexts.forLocale(Locale.FRENCH).apply("system-information.menu"))
                .isEqualTo("Information système");
        assertThat(SystemInformationTexts.forLocale(Locale.JAPANESE).apply("system-information.menu"))
                .isEqualTo("System information");
        assertThat(SystemInformationTexts.forLocale(null).apply("system-information.menu"))
                .isEqualTo("System information");
        assertThat(SystemInformationTexts.forLocale(Locale.UK).apply("unknown.key")).isEqualTo("unknown.key");
    }
}
