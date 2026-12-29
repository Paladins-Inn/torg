/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.i18n.time.UserTime;

import java.time.LocalDate;

/**
 * Shows Core Earth Dates (CED), the days of the game world (ADR-065). A CED has no time zone, so it is the same day for
 * every reader.
 */
public final class CoreEarthDates {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private CoreEarthDates() {
    }

    /**
     * @param time the formats of the reader.
     * @param ced  the CED, or {@code null}.
     * @return the day in the language of the reader, or {@code null}.
     */
    public static String label(final UserTime time, final LocalDate ced) {
        // The start of the day in the zone of the reader: the format converts into the same zone, so the day stays.
        return ced == null ? null : time.date(ced.atStartOfDay(time.zone()).toOffsetDateTime());
    }

    /**
     * @param ced the CED, or {@code null}.
     * @return the day as {@code yyyy-MM-dd} for the attribute {@code datetime}, or {@code null}.
     */
    static String iso(final LocalDate ced) {
        return ced == null ? null : ced.toString();
    }
}
