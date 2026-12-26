/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.time.ZoneId;

/**
 * The rule of the time zones of the user profiles (ADR-044): a time zone is an IANA region id that the JDK knows, for
 * example {@code Europe/Berlin}, with at most {@value #MAX_LENGTH} characters. The default zone is {@value #UTC}.
 */
public final class TimeZoneIds {
    /** The default zone. */
    public static final String UTC = "UTC";
    /** Maximum length of a stored zone id (column {@code time_zone}). */
    public static final int MAX_LENGTH = 64;

    private TimeZoneIds() {
    }

    /**
     * @param id a zone id; may be {@code null}.
     * @return {@code true} if the id is a known region id of at most {@value #MAX_LENGTH} characters.
     */
    public static boolean isKnown(final String id) {
        return id != null && id.length() <= MAX_LENGTH && ZoneId.getAvailableZoneIds().contains(id);
    }

    /**
     * @param id a zone id; may be {@code null}, blank, or unknown.
     * @return the stripped id if it is known, else {@value #UTC}.
     */
    public static String orUtc(final String id) {
        String stripped = id == null ? null : id.strip();
        return isKnown(stripped) ? stripped : UTC;
    }
}
