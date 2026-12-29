/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import de.paladinsinn.torg.core.i18n.LanguageParamInterceptor;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.TorgLocaleResolver;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.DispatcherServlet;

import static org.assertj.core.api.Assertions.assertThat;

/** Which switch of the language sets the cookie, and for how long (ADR-067). */
class LanguageSwitchConsentTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final TorgLocaleResolver resolver = new TorgLocaleResolver(properties);

    @ParameterizedTest
    @CsvSource({
        // Without permission: only the switch on an own page, and only for the session.
        "lang, same-origin, 1, session", "lang, , 1, session", "lang, cross-site, 1, none", "lang, same-site, 1, none",
        "lang, none, 1, none", "hl, cross-site, 1, none", "lang, cross-site, , none",
        // With permission: every switch, for a year.
        "lang, same-origin, 1.lang, year", "lang, cross-site, 1.lang, year", "lang, none, 1.lang.tz, year",
        // The language of one page is never remembered.
        "page-lang, same-origin, 1.lang, none", "page-lang, same-origin, 1, none"})
    void aSwitchSetsTheCookieOnlyWhenItMay(final String parameter, final String origin, final String consent,
                                           final String cookie) {
        var request = new MockHttpServletRequest();
        request.setAttribute(DispatcherServlet.LOCALE_RESOLVER_ATTRIBUTE, resolver);
        request.setParameter(parameter, "de");
        if (origin != null) {
            request.addHeader("Sec-Fetch-Site", origin);
        }
        if (consent != null) {
            request.setCookies(new Cookie("TORG_CONSENT", consent));
        }
        var response = new MockHttpServletResponse();

        new LanguageParamInterceptor(properties).preHandle(request, response, this);

        assertThat(resolver.resolveLocale(request).toLanguageTag()).as("the page").isEqualTo("de");
        String header = response.getHeader("Set-Cookie");
        switch (cookie) {
            case "none" -> assertThat(header).isNull();
            case "session" -> assertThat(header).contains("TORG_LANG=de").doesNotContain("Max-Age");
            default -> assertThat(header).contains("TORG_LANG=de", "Max-Age=31536000");
        }
    }
}
