/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormTimes;
import de.paladinsinn.torg.core.i18n.time.TimeForms;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * The conversion of the date fields of the admin form of the system information (ADR-059) with the time functions of
 * {@code torg-i18n} (ADR-044): the start is 00:00:00 and the end is 23:59:59 of the day in the time zone of the user,
 * stored as UTC.
 */
@Component
@ConditionalOnProperty(prefix = "torg.system-information", name = "enabled", havingValue = "true")
public class UserTimeSystemInformationFormTimes implements SystemInformationFormTimes {
    @Override
    public OffsetDateTime startOf(final LocalDate date, final ZoneId zone) {
        return TimeForms.startOfDay(date.toString(), zone).value().orElseThrow();
    }

    @Override
    public OffsetDateTime endOf(final LocalDate date, final ZoneId zone) {
        return TimeForms.endOfDay(date.toString(), zone).value().orElseThrow();
    }

    @Override
    public LocalDate dateOf(final OffsetDateTime value, final ZoneId zone) {
        return LocalDate.parse(TimeForms.dateField(value, zone));
    }
}
