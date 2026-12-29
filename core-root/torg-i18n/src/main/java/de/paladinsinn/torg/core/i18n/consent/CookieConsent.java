/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.WebUtils;

import java.util.regex.Pattern;

/**
 * The decision of a visitor about the optional cookies (ADR-067). It lives only in the consent cookie of the browser,
 * as {@code <version>[.lang][.tz]}, for example {@code 1.lang.tz}.
 *
 * @param decided  whether the visitor has decided; without a decision nothing optional is allowed.
 * @param language whether the language cookie may last longer than the browser session.
 * @param timeZone whether the time zone cookie may be set.
 */
public record CookieConsent(boolean decided, boolean language, boolean timeZone) {
    /** No decision yet. */
    public static final CookieConsent UNDECIDED = new CookieConsent(false, false, false);

    /** The version of the explained cookies. A new version asks every visitor again. */
    static final String VERSION = "1";
    private static final String REQUEST_ATTRIBUTE = CookieConsent.class.getName();
    private static final String LANGUAGE_ENTRY = ".lang";
    private static final String TIME_ZONE_ENTRY = ".tz";
    private static final Pattern FORMAT = Pattern.compile(VERSION + "(\\.lang)?(\\.tz)?");

    /**
     * @param language whether the visitor allows the lasting language cookie.
     * @param timeZone whether the visitor allows the time zone cookie.
     * @return the decision.
     */
    public static CookieConsent of(final boolean language, final boolean timeZone) {
        return new CookieConsent(true, language, timeZone);
    }

    /**
     * @param request    the request.
     * @param properties the configuration with the name of the cookie.
     * @return the decision that this request made, else the one of its cookie, else {@link #UNDECIDED}.
     */
    public static CookieConsent of(final HttpServletRequest request, final TorgI18nProperties properties) {
        if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof CookieConsent made) {
            return made;
        }
        var cookie = WebUtils.getCookie(request, properties.getConsentCookieName());
        return cookie == null ? UNDECIDED : parse(cookie.getValue());
    }

    /**
     * @param value the value of the cookie; may be {@code null}.
     * @return the decision; {@link #UNDECIDED} for another version or an invalid value.
     */
    static CookieConsent parse(final String value) {
        var matcher = FORMAT.matcher(value == null ? "" : value);
        return matcher.matches() ? of(matcher.group(1) != null, matcher.group(2) != null) : UNDECIDED;
    }

    /** @return the value of the cookie for a decision. */
    String value() {
        return VERSION + (language ? LANGUAGE_ENTRY : "") + (timeZone ? TIME_ZONE_ENTRY : "");
    }

    /**
     * Makes this decision the one of the current request.
     *
     * @param request the request.
     */
    void applyTo(final HttpServletRequest request) {
        request.setAttribute(REQUEST_ATTRIBUTE, this);
    }
}
