/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.servlet.LocaleResolver;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Resolves the language of a request: cookie, then {@code Accept-Language}, then the default (ADR-044). It never
 * creates a session, so anonymous browsing stays session-free. {@link #setLocale} remembers the choice in a cookie
 * and makes it visible to the rest of the current request.
 */
public class TorgLocaleResolver implements LocaleResolver {
    static final String REQUEST_ATTRIBUTE = TorgLocaleResolver.class.getName() + ".LOCALE";
    private static final Duration COOKIE_MAX_AGE = Duration.ofDays(365);

    private final TorgI18nProperties properties;

    public TorgLocaleResolver(TorgI18nProperties properties) {
        this.properties = properties;
    }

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
        var cookie = ResponseCookie.from(properties.getCookieName(), chosen == null ? "" : chosen.toLanguageTag())
                .path(contextPath.isEmpty() ? "/" : contextPath)
                .maxAge(chosen == null ? Duration.ZERO : COOKIE_MAX_AGE)
                .sameSite("Lax")
                .httpOnly(true)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        request.setAttribute(REQUEST_ATTRIBUTE, chosen != null ? chosen : properties.getDefaultLocale());
    }

    /**
     * @param languageRanges a language tag or an {@code Accept-Language} header value, may be {@code null}
     * @return the supported locale that best matches, honouring the order of preference (any {@code en-*} range
     *         matches {@code en-GB}); empty if there is none or the value is malformed
     */
    Optional<Locale> match(String languageRanges) {
        if (languageRanges == null || languageRanges.isBlank()) {
            return Optional.empty();
        }
        List<Locale.LanguageRange> ranges;
        try {
            ranges = Locale.LanguageRange.parse(languageRanges);
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
        // In order of the user's preference: the first range that any supported locale satisfies wins.
        for (var range : ranges) {
            if (range.getWeight() <= 0 || "*".equals(range.getRange())) {
                continue;
            }
            var single = List.of(range);
            var exact = Locale.lookup(single, properties.getSupportedLocales());
            if (exact != null) {
                return Optional.of(exact);
            }
            // en-US is satisfied by en-GB: fall back to any supported variant of the same language
            var language = new Locale.LanguageRange(range.getRange().split("-")[0]);
            var broader = Locale.filter(List.of(language), properties.getSupportedLocales());
            if (!broader.isEmpty()) {
                return Optional.of(broader.getFirst());
            }
        }
        return Optional.empty();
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
