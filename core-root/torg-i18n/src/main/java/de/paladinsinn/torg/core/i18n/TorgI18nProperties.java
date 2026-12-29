/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/** Configuration of the shared internationalization ({@code torg.i18n}, ADR-044). */
@Getter
@Setter
@ConfigurationProperties("torg.i18n")
public class TorgI18nProperties {
    /** Languages the user may choose; the first matching one is used for {@code Accept-Language}. */
    private List<Locale> supportedLocales = List.of(
            Locale.forLanguageTag("en-GB"), Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es-ES"));

    /** Language used if the user expressed no (supported) preference. */
    private Locale defaultLocale = Locale.forLanguageTag("en-GB");

    /**
     * Default time zone: the zone of the web UI if neither the application knows the zone of the signed-in user nor
     * the browser sent its zone, and the zone of {@code MessageLocalizer.date}.
     */
    private ZoneId timeZone = ZoneId.of("UTC");

    /** Name of the cookie remembering the chosen language. */
    private String cookieName = "TORG_LANG";

    /** Name of the cookie in which the script {@code /torg/js/time-zone.js} stores the time zone of the browser. */
    private String timeZoneCookieName = "TORG_TZ";

    /** Name of the cookie with the decision of the visitor about the optional cookies (ADR-067). */
    private String consentCookieName = "TORG_CONSENT";

    /** Pages below the context path that stay readable before the visitor has decided: the legal texts (ADR-067). */
    private List<String> consentExemptPaths = List.of("/articles/imprint", "/articles/data-protection");

    /** Name of the request parameter that switches the language. */
    private String paramName = "lang";

    /** Further names of the request parameter, as other sites use them: {@code hl} is the one of Google. */
    private List<String> aliasParamNames = List.of("hl");

    /** Name of the request parameter that shows one page in a language and never sets the cookie (ADR-067). */
    private String pageParamName = "page-lang";

    /** Paths where neither the language switch nor the language headers apply (immutable assets). */
    private List<String> excludedPaths = List.of("/images/**", "/webjars/**", "/actuator/**");
}
