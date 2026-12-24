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
import java.util.List;
import java.util.Optional;

/**
 * Resolves the time zone of a request in this order (ADR-044):
 * <ol>
 *     <li>the zone of the signed-in user from the {@link UserTimeZoneProvider} beans of the application, in their
 *     order;</li>
 *     <li>the zone of the browser from the cookie {@code torg.i18n.time-zone-cookie-name} (default {@code TORG_TZ}),
 *     which the script {@code /torg/js/time-zone.js} writes;</li>
 *     <li>the default zone {@code torg.i18n.time-zone} (default UTC).</li>
 * </ol>
 * Invalid zone ids are ignored. The result is kept in a request attribute, so a provider runs once per request. The
 * resolver never creates a session.
 */
public class TorgTimeZoneResolver implements TimeZoneResolver {
    static final String REQUEST_ATTRIBUTE = TorgTimeZoneResolver.class.getName() + ".ZONE";

    private final TorgI18nProperties properties;
    private final List<UserTimeZoneProvider> providers;

    /**
     * @param properties the configuration of the module.
     * @param providers  the providers of the application in their order; may be empty.
     */
    public TorgTimeZoneResolver(TorgI18nProperties properties, List<UserTimeZoneProvider> providers) {
        this.properties = properties;
        this.providers = List.copyOf(providers);
    }

    @Override
    public ZoneId resolveTimeZone(HttpServletRequest request) {
        if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof ZoneId resolved) {
            return resolved;
        }
        var zone = resolve(request);
        request.setAttribute(REQUEST_ATTRIBUTE, zone);
        return zone;
    }

    private ZoneId resolve(HttpServletRequest request) {
        for (var provider : providers) {
            var zone = provider.timeZoneId(request).flatMap(TimeZones::parse);
            if (zone.isPresent()) {
                return zone.get();
            }
        }
        return browserZone(request).orElse(properties.getTimeZone());
    }

    private Optional<ZoneId> browserZone(HttpServletRequest request) {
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

    private static Optional<String> decode(String value) {
        try {
            return Optional.of(URLDecoder.decode(value, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }
}
