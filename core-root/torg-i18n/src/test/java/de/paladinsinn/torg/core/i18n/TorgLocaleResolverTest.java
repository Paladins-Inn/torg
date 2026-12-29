/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class TorgLocaleResolverTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final TorgLocaleResolver resolver = new TorgLocaleResolver(properties);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    private Locale resolve() {
        return resolver.resolveLocale(request);
    }

    @Test
    void withoutAnyPreferenceTheDefaultApplies() {
        assertThat(resolve()).isEqualTo(Locale.forLanguageTag("en-GB"));
        properties.setDefaultLocale(Locale.FRENCH);
        assertThat(resolve()).isEqualTo(Locale.FRENCH);
    }

    @Test
    void theCookieWinsOverAcceptLanguage() {
        request.setCookies(new Cookie("OTHER", "fr"), new Cookie("TORG_LANG", "de"));
        request.addHeader("Accept-Language", "fr");

        assertThat(resolve()).isEqualTo(Locale.GERMAN);
    }

    @Test
    void anUnsupportedCookieFallsThroughToAcceptLanguage() {
        request.setCookies(new Cookie("TORG_LANG", "xx"));
        request.addHeader("Accept-Language", "fr");

        assertThat(resolve()).isEqualTo(Locale.FRENCH);
    }

    @Test
    void otherCookiesAreIgnored() {
        request.setCookies(new Cookie("OTHER", "de"));

        assertThat(resolve()).isEqualTo(Locale.forLanguageTag("en-GB"));
    }

    @Test
    void acceptLanguageHonoursTheOrderOfPreference() {
        request.addHeader("Accept-Language", "ja, en-US;q=0.9, fr;q=0.5");
        assertThat(resolve()).isEqualTo(Locale.forLanguageTag("en-GB"));

        var preferGerman = new MockHttpServletRequest();
        preferGerman.addHeader("Accept-Language", "de-AT,de;q=0.9,en;q=0.8");
        assertThat(resolver.resolveLocale(preferGerman)).isEqualTo(Locale.GERMAN);

        var spanish = new MockHttpServletRequest();
        spanish.addHeader("Accept-Language", "es-MX, es;q=0.8");
        assertThat(resolver.resolveLocale(spanish)).isEqualTo(Locale.forLanguageTag("es-ES"));
    }

    @Test
    void unsupportedMalformedZeroWeightAndWildcardPreferencesFallBackToTheDefault() {
        for (var header : new String[] {"ja", "???", "de;q=0", "*", ""}) {
            var other = new MockHttpServletRequest();
            other.addHeader("Accept-Language", header);
            assertThat(resolver.resolveLocale(other)).as(header).isEqualTo(Locale.forLanguageTag("en-GB"));
        }
    }

    @Test
    void setLocaleWritesAHardenedCookieAndNeverCreatesASession() {
        request.setCookies(new Cookie("TORG_CONSENT", "1.lang"));
        var response = new MockHttpServletResponse();

        resolver.setLocale(request, response, Locale.GERMAN);

        var header = response.getHeader("Set-Cookie");
        assertThat(header).contains("TORG_LANG=de", "Path=/", "Max-Age=31536000", "SameSite=Lax", "HttpOnly");
        assertThat(request.getSession(false)).isNull();
        assertThat(resolve()).isEqualTo(Locale.GERMAN);
    }

    @Test
    void withoutConsentTheCookieEndsWithTheBrowserSession() {
        var response = new MockHttpServletResponse();

        resolver.setLocale(request, response, Locale.GERMAN);

        assertThat(response.getHeader("Set-Cookie")).contains("TORG_LANG=de").doesNotContain("Max-Age", "Expires");
    }

    @Test
    void theCookieIsScopedToTheContextPath() {
        request.setContextPath("/operatives");
        var response = new MockHttpServletResponse();

        resolver.setLocale(request, response, Locale.FRENCH);

        assertThat(response.getHeader("Set-Cookie")).contains("Path=/operatives");
    }

    @Test
    void unsupportedLocalesAndNullClearTheChoice() {
        var response = new MockHttpServletResponse();
        resolver.setLocale(request, response, Locale.JAPANESE);
        assertThat(response.getHeader("Set-Cookie")).contains("TORG_LANG=;", "Max-Age=0");
        assertThat(resolve()).isEqualTo(Locale.forLanguageTag("en-GB"));

        var cleared = new MockHttpServletResponse();
        resolver.setLocale(new MockHttpServletRequest(), cleared, null);
        assertThat(cleared.getHeader("Set-Cookie")).contains("Max-Age=0");
    }

    @Test
    void customNamesAreUsed() {
        properties.setCookieName("LANG2");
        request.setCookies(new Cookie("LANG2", "fr"), new Cookie("TORG_LANG", "de"));

        assertThat(resolve()).isEqualTo(Locale.FRENCH);
    }
}
