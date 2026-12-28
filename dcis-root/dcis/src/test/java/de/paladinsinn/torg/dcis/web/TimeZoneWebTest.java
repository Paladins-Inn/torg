/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time zone of the DCIS web UI (ADR-044): the localizer that shows timestamps in the zone of the user, and the zone
 * of the form helpers. {@code torg-security} takes the zone from the user profile and from the browser.
 */
class TimeZoneWebTest {
    private static final OffsetDateTime VALUE = OffsetDateTime.of(2026, 12, 14, 23, 30, 0, 0, ZoneOffset.UTC);

    private final TorgI18nProperties properties = new TorgI18nProperties();

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
        LocaleContextHolder.resetLocaleContext();
    }

    private static void request() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @Test
    void theLocalizerOfThePagesShowsTimestampsInTheZoneOfTheUser() {
        LocaleContextHolder.setLocale(Locale.UK);
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("greeting", Locale.UK, "Hello");
        UserTime time = new UserTime(request -> ZoneId.of("Europe/Berlin"), properties, Clock.systemUTC())
                .withZone(ZoneId.of("Europe/Berlin"), Locale.UK);

        MessageLocalizer localizer = new WebTimeConfiguration().messageLocalizer(messages, properties, time);

        assertThat(localizer).isInstanceOf(UserTimeLocalizer.class);
        assertThat(localizer.date(VALUE)).isEqualTo("15 Dec 2026, 00:30 CET");
        assertThat(localizer.date(null)).isEmpty();
        assertThat(localizer.text("greeting")).isEqualTo("Hello");
    }

    @Test
    void theFormHelpersUseTheZoneOfTheUserOrTheConfiguredZone() {
        UserTime tokyo = new UserTime(request -> ZoneId.of("Asia/Tokyo"), properties, Clock.systemUTC())
                .withZone(ZoneId.of("Asia/Tokyo"), Locale.UK);
        FormDates dates = new FormDates(tokyo);
        FormDates configured = new FormDates(properties);

        assertThat(dates.time()).isSameAs(tokyo);
        assertThat(dates.zone()).isEqualTo(ZoneId.of("Asia/Tokyo"));
        assertThat(configured.zone()).isEqualTo(ZoneId.of("UTC"));
        properties.setTimeZone(ZoneId.of("Europe/Berlin"));
        assertThat(configured.zone()).as("read at every call").isEqualTo(ZoneId.of("Europe/Berlin"));
    }

    @Test
    void theConfiguredTimeFunctionsResolveTheConfiguredZoneForARequestToo() {
        UserTime configured = FormDates.configured(properties);
        request();

        // The resolver of the configured functions returns the configured zone for a request as well.
        assertThat(configured.zone()).isEqualTo(ZoneId.of("UTC"));
    }
}
