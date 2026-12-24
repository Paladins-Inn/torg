/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import gg.jte.TemplateOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class MessageLocalizerTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private MessageLocalizer localizer;

    @BeforeEach
    void setUp() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("i18n/test");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        localizer = new MessageLocalizer(messages, properties);
        LocaleContextHolder.setLocale(Locale.GERMAN);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void looksUpTheCurrentLanguageAndFallsBackToTheBaseBundle() {
        assertThat(localizer.lookup("plain")).isEqualTo("Einfacher Text");
        LocaleContextHolder.setLocale(Locale.FRENCH);
        assertThat(localizer.lookup("plain")).isEqualTo("Plain text");
    }

    @Test
    void aMissingKeyIsItsOwnText() {
        assertThat(localizer.lookup("no.such.key")).isEqualTo("no.such.key");
        assertThat(localizer.text("no.such.key", "x")).isEqualTo("no.such.key");
    }

    @Test
    void textReplacesPlaceholders() {
        assertThat(localizer.text("greeting", "Jane")).isEqualTo("Hallo Jane");
        LocaleContextHolder.setLocale(Locale.UK);
        assertThat(localizer.text("count", 3, 7)).isEqualTo("3 of 7");
        assertThat(localizer.text("count", 3)).isEqualTo("3 of ");
        assertThat(localizer.text("count", 3, null)).isEqualTo("3 of ");
        assertThat(localizer.text("plain")).isEqualTo("Plain text");
        assertThat(localizer.text("greeting", "$1 \\ Jane")).isEqualTo("Hello $1 \\ Jane");
    }

    @Test
    void apostrophesAreKept() {
        assertThat(localizer.text("quote", "ok")).isEqualTo("It's ok");
        assertThat(localizer.lookup("quote")).isEqualTo("It's {0}");
    }

    @Test
    void labelsUseTheMessageOrFallBackToTheHumanizedSlug() {
        assertThat(localizer.label("cosm", "core-earth")).isEqualTo("Kernerde");
        LocaleContextHolder.setLocale(Locale.UK);
        assertThat(localizer.label("cosm", "core-earth")).isEqualTo("Core Earth (en)");
        assertThat(localizer.label("cosm", "nile-empire")).isEqualTo("Nile Empire");
    }

    @Test
    void localizeIsProvidedForTemplates() {
        var written = new StringBuilder();
        localizer.localize("greeting", "Jane").writeTo(new StringOutput(written));
        assertThat(written).hasToString("Hallo Jane");
    }

    @Test
    void datesAreFormattedInTheCurrentLanguageAndConfiguredZone() {
        var instant = OffsetDateTime.parse("2026-12-14T23:30:00Z");
        properties.setTimeZone(ZoneId.of("Europe/Berlin"));
        assertThat(localizer.date(instant)).isEqualTo("15.12.2026, 00:30:00");
        properties.setTimeZone(ZoneId.of("UTC"));
        LocaleContextHolder.setLocale(Locale.UK);
        assertThat(localizer.date(instant)).isEqualTo("14 Dec 2026, 23:30:00");
        assertThat(localizer.date(null)).isEmpty();
    }

    @Test
    void exposesLocaleInformation() {
        assertThat(localizer.locale()).isEqualTo(Locale.GERMAN);
        assertThat(localizer.languageTag()).isEqualTo("de");
        assertThat(localizer.supportedLocales()).extracting(Locale::toLanguageTag)
                .containsExactly("en-GB", "de", "fr", "es-ES");
        assertThat(localizer.supportedLocales()).isInstanceOf(List.class);
    }

    @Test
    void languagesAreNamedInThemselvesAndCapitalised() {
        assertThat(localizer.languageName(Locale.GERMAN)).isEqualTo("Deutsch");
        assertThat(localizer.languageName(Locale.forLanguageTag("es-ES"))).isEqualTo("Español");
        assertThat(localizer.languageName(Locale.FRENCH)).isEqualTo("Français");
        assertThat(localizer.languageName(Locale.UK)).isEqualTo("English");
        assertThat(localizer.languageName(Locale.ROOT)).isEmpty();
    }

    private record StringOutput(StringBuilder target) implements TemplateOutput {
        @Override
        public void writeContent(String value) {
            target.append(value);
        }

        @Override
        public void writeContent(String value, int beginIndex, int endIndex) {
            target.append(value, beginIndex, endIndex);
        }

        @Override
        public void writeBinaryContent(byte[] value) {
            // not used by text templates
        }
    }
}
