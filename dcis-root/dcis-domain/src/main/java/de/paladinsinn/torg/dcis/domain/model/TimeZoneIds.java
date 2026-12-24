/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.ZoneId;

/**
 * DCIS rule for the time zones of user profiles and briefings (ADR-044): a time zone is an IANA region id that the JDK
 * knows, for example {@code Europe/Berlin}, with at most {@value #MAX_LENGTH} characters; offsets such as
 * {@code +02:00} do not count. The default zone is {@value #UTC}.
 *
 * @author klenkes74
 * @since 2.1.1
 */
public final class TimeZoneIds {
    /** The default zone of profiles and briefings without a zone of their own. */
    public static final String UTC = "UTC";
    /** Maximum length of a stored zone id (the column {@code time_zone}). */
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
