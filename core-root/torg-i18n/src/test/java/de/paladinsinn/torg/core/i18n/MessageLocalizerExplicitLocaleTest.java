/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** Localisation with an explicit locale, independent of the current request (ADR-044, ADR-055). */
class MessageLocalizerExplicitLocaleTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private MessageLocalizer localizer;

    @BeforeEach
    void setUp() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("i18n/test");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        localizer = new MessageLocalizer(messages, properties);
        LocaleContextHolder.setLocale(Locale.FRENCH);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void anExplicitLocaleWinsOverTheLocaleOfTheCurrentRequest() {
        var german = localizer.forLocale(Locale.GERMAN);

        assertThat(german.locale()).isEqualTo(Locale.GERMAN);
        assertThat(german.text("greeting", "Jane")).isEqualTo("Hallo Jane");
        assertThat(german.lookup("plain")).isEqualTo("Einfacher Text");
        assertThat(german.label("cosm", "core-earth")).isEqualTo("Kernerde");
        assertThat(german.languageTag()).isEqualTo("de");
        assertThat(localizer.locale()).isEqualTo(Locale.FRENCH);
    }

    @Test
    void theExplicitLocaleAlsoHoldsInAThreadWithoutRequest() throws Exception {
        var german = localizer.forLocale(Locale.GERMAN);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var text = executor.submit(() -> german.text("greeting", "Jane")).get();
            assertThat(text).isEqualTo("Hallo Jane");
        }
    }

    @Test
    void aRegionalVariantMatchesTheSupportedLanguage() {
        assertThat(localizer.forLocale(Locale.forLanguageTag("de-AT")).locale()).isEqualTo(Locale.GERMAN);
        assertThat(localizer.forLocale(Locale.US).locale()).isEqualTo(Locale.forLanguageTag("en-GB"));
        assertThat(localizer.forLocale(Locale.forLanguageTag("es-MX")).locale())
                .isEqualTo(Locale.forLanguageTag("es-ES"));
    }

    @Test
    void anUnsupportedOrMissingLocaleFallsBackToTheDefault() {
        var japanese = localizer.forLocale(Locale.JAPANESE);
        assertThat(japanese.locale()).isEqualTo(Locale.forLanguageTag("en-GB"));
        assertThat(japanese.text("greeting", "Jane")).isEqualTo("Hello Jane");
        assertThat(localizer.forLocale(null).locale()).isEqualTo(Locale.forLanguageTag("en-GB"));
        assertThat(localizer.forLocale(Locale.ROOT).locale()).isEqualTo(Locale.forLanguageTag("en-GB"));
    }

    @Test
    void datesUseTheExplicitLocale() {
        var instant = OffsetDateTime.parse("2026-12-14T23:30:00Z");
        properties.setTimeZone(ZoneId.of("Europe/Berlin"));
        assertThat(localizer.forLocale(Locale.GERMAN).date(instant)).isEqualTo("15.12.2026, 00:30:00");
    }

    @Test
    void theLocalizerWithAnExplicitLocaleKeepsTheSupportedLocales() {
        assertThat(localizer.forLocale(Locale.GERMAN).supportedLocales())
                .isEqualTo(List.copyOf(properties.getSupportedLocales()));
    }
}
