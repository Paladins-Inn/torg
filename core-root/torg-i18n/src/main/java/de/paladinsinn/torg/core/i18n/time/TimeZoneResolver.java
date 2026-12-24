/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import jakarta.servlet.http.HttpServletRequest;

import java.time.ZoneId;

/**
 * Resolves the time zone a web page shows times in, like the {@code LocaleResolver} resolves its language (ADR-044).
 * It is meant for the web UI only: REST APIs always use UTC.
 */
@FunctionalInterface
public interface TimeZoneResolver {
    /**
     * @param request the current web request.
     * @return the time zone of the user; never {@code null}.
     */
    ZoneId resolveTimeZone(HttpServletRequest request);
}
