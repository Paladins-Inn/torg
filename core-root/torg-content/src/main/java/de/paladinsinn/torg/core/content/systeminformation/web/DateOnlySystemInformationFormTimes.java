/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * The default conversion of the date fields of the admin form (ADR-059): the start is 00:00:00 and the end is 23:59:59
 * of the day in the time zone of the user.
 */
public class DateOnlySystemInformationFormTimes implements SystemInformationFormTimes {
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);

    @Override
    public OffsetDateTime startOf(final LocalDate date, final ZoneId zone) {
        return date.atStartOfDay(zone).toOffsetDateTime();
    }

    @Override
    public OffsetDateTime endOf(final LocalDate date, final ZoneId zone) {
        return date.atTime(END_OF_DAY).atZone(zone).toOffsetDateTime();
    }

    @Override
    public LocalDate dateOf(final OffsetDateTime value, final ZoneId zone) {
        return value.atZoneSameInstant(zone).toLocalDate();
    }
}
