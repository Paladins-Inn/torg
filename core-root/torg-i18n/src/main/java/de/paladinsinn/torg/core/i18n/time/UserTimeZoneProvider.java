/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

/**
 * Service provider interface of an application: the time zone of the signed-in user, for example the zone stored in
 * the user profile (ADR-044). {@link TorgTimeZoneResolver} asks every provider bean in their order before it uses the
 * zone of the browser. An invalid zone id is ignored.
 */
@FunctionalInterface
public interface UserTimeZoneProvider {
    /**
     * @param request the current web request.
     * @return the IANA zone id of the signed-in user, for example {@code Europe/Berlin}; empty for anonymous visitors
     *         or users without a zone.
     */
    Optional<String> timeZoneId(HttpServletRequest request);
}
