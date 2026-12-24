/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Converts between the date fields of the admin form and the timestamps of the system information (ADR-059). The form
 * shows dates only; the start of a day begins the window, the end of a day ends it, both in the time zone of the user.
 * An application MAY replace the default {@link DateOnlySystemInformationFormTimes} with a bean of its own, for example
 * one that uses the date helpers of {@code torg-i18n}.
 */
public interface SystemInformationFormTimes {
    /** @return the first moment of the day in the zone. */
    OffsetDateTime startOf(LocalDate date, ZoneId zone);

    /** @return the last second of the day in the zone. */
    OffsetDateTime endOf(LocalDate date, ZoneId zone);

    /** @return the day of the timestamp in the zone. */
    LocalDate dateOf(OffsetDateTime value, ZoneId zone);
}
