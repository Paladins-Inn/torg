/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import jakarta.servlet.http.HttpServletRequest;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.Optional;

/**
 * The time zone of the browser of a request (ADR-044): the cookie {@code torg.i18n.time-zone-cookie-name} (default
 * {@code TORG_TZ}) that the script {@code /torg/js/time-zone.js} writes.
 */
public final class BrowserTimeZone {
    private BrowserTimeZone() {
    }

    /**
     * @param request    the request.
     * @param properties the configuration of the module with the name of the cookie.
     * @return the zone of the browser; empty without the cookie and for an unknown zone.
     */
    public static Optional<ZoneId> of(final HttpServletRequest request, final TorgI18nProperties properties) {
        var cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (var cookie : cookies) {
            if (properties.getTimeZoneCookieName().equals(cookie.getName())) {
                return decode(cookie.getValue()).flatMap(TimeZones::parse);
            }
        }
        return Optional.empty();
    }

    private static Optional<String> decode(final String value) {
        try {
            return Optional.of(URLDecoder.decode(value, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }
}
