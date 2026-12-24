/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The time functions of the web UI (ADR-044): the {@link MessageLocalizer} of the pages shows timestamps in the time zone
 * of the user ({@link UserTimeLocalizer}). It replaces the localizer of {@code torg-i18n}, which backs off.
 */
@Configuration
public class WebTimeConfiguration {
    /**
     * @param messages   the bundles.
     * @param properties the configuration of {@code torg-i18n}.
     * @param time       the time functions in the zone of the current request.
     * @return the localizer of the pages.
     */
    @Bean
    public MessageLocalizer messageLocalizer(final MessageSource messages, final TorgI18nProperties properties,
                                             final UserTime time) {
        return new UserTimeLocalizer(messages, properties, time);
    }
}
