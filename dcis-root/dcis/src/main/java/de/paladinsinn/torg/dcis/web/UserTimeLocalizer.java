/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.springframework.context.MessageSource;

import java.time.OffsetDateTime;

/**
 * The {@link MessageLocalizer} of the DCIS web UI: it shows every timestamp in the time zone of the user (ADR-044), so
 * every page, tile, calendar, and history entry that uses {@code t.date(value)} shows the date, the time, and the
 * abbreviation of the zone of the user. All other texts come unchanged from {@link MessageLocalizer}. Localizers for a
 * fixed language ({@link #forLocale(java.util.Locale)}), for example of a notification, keep the default zone.
 */
public class UserTimeLocalizer extends MessageLocalizer {
    private final UserTime time;

    /**
     * @param messages   the bundles.
     * @param properties the configuration of {@code torg-i18n}.
     * @param time       the time functions in the zone of the current request.
     */
    public UserTimeLocalizer(final MessageSource messages, final TorgI18nProperties properties, final UserTime time) {
        super(messages, properties);
        this.time = time;
    }

    /**
     * @param value the timestamp; may be {@code null}.
     * @return the date, the time, and the zone abbreviation in the zone of the user, for example
     *         {@code 15 Dec 2026, 00:30 CET}; empty for {@code null}.
     */
    @Override
    public String date(final OffsetDateTime value) {
        return time.dateTime(value);
    }
}
