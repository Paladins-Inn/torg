/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.profile;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.TimeZones;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import jakarta.servlet.http.Cookie;
import lombok.RequiredArgsConstructor;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.Optional;

/**
 * The time zone of the browser of the current login request (ADR-044, ADR-064): the cookie
 * {@code torg.i18n.time-zone-cookie-name} (default {@code TORG_TZ}) that the script {@code /torg/js/time-zone.js} of
 * {@code torg-i18n} writes. The OIDC sign-in that creates a user profile takes it as the zone of the new profile;
 * without the cookie the profile gets UTC.
 */
@RequiredArgsConstructor
public class BrowserTimeZone implements LoginTimeZoneSource {
    private final TorgI18nProperties properties;

    @Override
    public Optional<String> current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return Optional.empty();
        }
        Cookie[] cookies = attributes.getRequest().getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (properties.getTimeZoneCookieName().equals(cookie.getName())) {
                return decode(cookie.getValue()).flatMap(TimeZones::parse).map(ZoneId::getId);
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
