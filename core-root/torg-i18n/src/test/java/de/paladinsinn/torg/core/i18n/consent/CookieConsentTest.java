/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The decision of the visitor, the local pages, and the texts of the cookie consent (ADR-067). */
class CookieConsentTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @ParameterizedTest
    @CsvSource({"1,false,false", "1.lang,true,false", "1.tz,false,true", "1.lang.tz,true,true"})
    void aDecisionSurvivesTheCookie(final String value, final boolean language, final boolean timeZone) {
        assertThat(CookieConsent.of(language, timeZone).value()).isEqualTo(value);
        assertThat(CookieConsent.parse(value)).isEqualTo(new CookieConsent(true, language, timeZone));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "0", "2.lang.tz", "1.tz.lang", "1.other", "yes"})
    void otherVersionsAndInvalidValuesAreNoDecision(final String value) {
        assertThat(CookieConsent.parse(value)).isEqualTo(CookieConsent.UNDECIDED);
    }

    @Test
    void theDecisionOfTheRequestWinsOverItsCookie() {
        assertThat(CookieConsent.of(request, properties)).isEqualTo(CookieConsent.UNDECIDED);
        request.setCookies(new Cookie("TORG_CONSENT", "1.tz"));
        assertThat(CookieConsent.of(request, properties)).isEqualTo(CookieConsent.of(false, true));
        CookieConsent.of(true, false).applyTo(request);
        assertThat(CookieConsent.of(request, properties)).isEqualTo(CookieConsent.of(true, false));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "page", "//evil.example", "/\\evil.example", "https://evil.example/", "/a#b", "/a b",
        "/a\r\nSet-Cookie: x=y", "/ä"})
    void onlyLocalPagesCount(final String page) {
        assertThat(LocalPage.of(page, "/home")).isEqualTo("/home");
    }

    @Test
    void aTooLongPageDoesNotCount() {
        assertThat(LocalPage.of("/" + "a".repeat(2048), "/home")).isEqualTo("/home");
    }

    @ParameterizedTest
    @CsvSource({"/,/", "/a?faction=x,/a?faction=x", "/a?cookie-settings,/a", "/a?cookie-settings=1&&b=2,/a?b=2",
        "/a?b=2&cookie-settings,/a?b=2", "/a?cookie-settings-x=1,/a?cookie-settings-x=1"})
    void thePageLosesOnlyTheParameterThatOpensTheDialog(final String page, final String expected) {
        assertThat(LocalPage.of(page, "/home")).isEqualTo(expected);
    }

    @Test
    void openingKeepsTheQuery() {
        assertThat(LocalPage.opened("/a")).isEqualTo("/a?cookie-settings=open");
        assertThat(LocalPage.opened("/a?b=2")).isEqualTo("/a?b=2&cookie-settings=open");
    }

    @Test
    void everyLanguageCarriesEveryText() {
        assertThat(ResourceBundleCompleteness.problems(CookieTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es")), List.of())).isEmpty();
        assertThat(CookieTexts.forLocale(Locale.GERMAN).apply("action.necessary")).isEqualTo("Nur notwendige");
        assertThat(CookieTexts.forLocale(Locale.JAPANESE).apply("action.necessary")).isEqualTo("Only necessary");
    }
}
