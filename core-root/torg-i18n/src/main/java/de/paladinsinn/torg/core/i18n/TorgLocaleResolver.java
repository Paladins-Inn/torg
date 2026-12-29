/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import de.paladinsinn.torg.core.i18n.consent.CookieConsent;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.servlet.LocaleResolver;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * Resolves the language of a request: cookie, then {@code Accept-Language}, then the default (ADR-044). It never
 * creates a session, so anonymous browsing stays session-free. {@link #setLocale} remembers the choice in a cookie
 * and makes it visible to the rest of the current request. The cookie ends with the browser session unless the visitor
 * allows it to last (ADR-067).
 */
@RequiredArgsConstructor
public class TorgLocaleResolver implements LocaleResolver {
    static final String REQUEST_ATTRIBUTE = TorgLocaleResolver.class.getName() + ".LOCALE";
    private static final Duration COOKIE_MAX_AGE = Duration.ofDays(365);
    /** A negative age writes no {@code Max-Age}: the cookie ends with the browser session. */
    private static final Duration SESSION = Duration.ofSeconds(-1);

    private final TorgI18nProperties properties;

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof Locale chosen) {
            return chosen;
        }
        var cookie = cookie(request);
        if (cookie.isPresent()) {
            var match = match(cookie.get().getValue());
            if (match.isPresent()) {
                return match.get();
            }
        }
        return match(request.getHeader(HttpHeaders.ACCEPT_LANGUAGE)).orElse(properties.getDefaultLocale());
    }

    @Override
    public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
        var chosen = locale == null ? null : match(locale.toLanguageTag()).orElse(null);
        var contextPath = request.getContextPath();
        var lasting = CookieConsent.of(request, properties).language() ? COOKIE_MAX_AGE : SESSION;
        var cookie = ResponseCookie.from(properties.getCookieName(), chosen == null ? "" : chosen.toLanguageTag())
                .path(contextPath.isEmpty() ? "/" : contextPath)
                .maxAge(chosen == null ? Duration.ZERO : lasting)
                .sameSite("Lax")
                .httpOnly(true)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        request.setAttribute(REQUEST_ATTRIBUTE, chosen != null ? chosen : properties.getDefaultLocale());
    }

    /**
     * Uses a language for the current request only.
     *
     * @param request the request.
     * @param locale  a supported locale.
     */
    void useOnce(HttpServletRequest request, Locale locale) {
        request.setAttribute(REQUEST_ATTRIBUTE, locale);
    }

    /**
     * Writes the language cookie of the request again, so that its lifetime follows a new decision of the visitor.
     *
     * @param request  the request with the decision.
     * @param response the response; it stays unchanged without a language cookie.
     */
    public void renew(HttpServletRequest request, HttpServletResponse response) {
        cookie(request).flatMap(cookie -> match(cookie.getValue()))
                .ifPresent(locale -> setLocale(request, response, locale));
    }

    /**
     * @param languageRanges a language tag or an {@code Accept-Language} header value, may be {@code null}
     * @return the supported locale that best matches, honouring the order of preference (any {@code en-*} range
     *         matches {@code en-GB}); empty if there is none or the value is malformed
     */
    Optional<Locale> match(String languageRanges) {
        return LocaleMatcher.match(languageRanges, properties.getSupportedLocales());
    }

    private Optional<Cookie> cookie(HttpServletRequest request) {
        var cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (var cookie : cookies) {
            if (properties.getCookieName().equals(cookie.getName())) {
                return Optional.of(cookie);
            }
        }
        return Optional.empty();
    }
}
