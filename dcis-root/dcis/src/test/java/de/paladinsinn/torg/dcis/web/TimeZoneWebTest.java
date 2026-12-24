/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The time zone of the DCIS web UI (ADR-044): the zone of the user profile for signed-in users, the zone of the browser
 * from the cookie of {@code torg-i18n}, the localizer that shows timestamps in the zone of the user, and the zone of
 * the form helpers.
 */
class TimeZoneWebTest {
    private static final OperativeCaller USER = new OperativeCaller("syn-user", Set.of("HANDLER"),
            "https://sso.example.invalid/realms/syn", "sub-syn-user", null);
    private static final OffsetDateTime VALUE = OffsetDateTime.of(2026, 12, 14, 23, 30, 0, 0, ZoneOffset.UTC);

    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final ProfileTimeZoneProvider provider = new ProfileTimeZoneProvider(callers, profiles);
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final BrowserTimeZone browser = new BrowserTimeZone(properties);

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
        LocaleContextHolder.resetLocaleContext();
    }

    private static UserProfile profile(final String zone) {
        return UserProfile.builder().timeZone(zone).build();
    }

    @Test
    void anAnonymousVisitorHasNoProfileZone() {
        when(callers.from(any())).thenReturn(OperativeCaller.anonymous());

        assertThat(provider.timeZoneId(new MockHttpServletRequest())).isEmpty();
        verifyNoInteractions(profiles);
    }

    @Test
    void aSignedInUserHasTheZoneOfTheOwnProfile() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("syn-user", "n/a"));
        when(callers.from(any())).thenReturn(USER);
        when(profiles.findOwn(USER)).thenReturn(Optional.of(profile("Europe/Berlin")));

        assertThat(provider.timeZoneId(new MockHttpServletRequest())).contains("Europe/Berlin");
    }

    @Test
    void aUserWithoutProfileOrAFailingLookupHasNoProfileZone() {
        when(callers.from(any())).thenReturn(USER);
        when(profiles.findOwn(USER)).thenReturn(Optional.empty());
        assertThat(provider.timeZoneId(new MockHttpServletRequest())).isEmpty();

        when(profiles.findOwn(USER)).thenThrow(new IllegalStateException("database down"));
        assertThat(provider.timeZoneId(new MockHttpServletRequest())).isEmpty();
    }

    private static void request(final Cookie... cookies) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (cookies.length > 0) {
            request.setCookies(cookies);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void theZoneOfTheBrowserComesFromTheCookieOfTheRequest() {
        request(new Cookie("TORG_LANG", "de"), new Cookie("TORG_TZ", "America%2FNew_York"));

        assertThat(browser.current()).contains("America/New_York");
    }

    @Test
    void withoutRequestCookieOrValidZoneTheBrowserZoneIsUnknown() {
        assertThat(browser.current()).as("outside a request").isEmpty();

        request();
        assertThat(browser.current()).as("without cookies").isEmpty();

        request(new Cookie("TORG_LANG", "de"));
        assertThat(browser.current()).as("without the zone cookie").isEmpty();

        request(new Cookie("TORG_TZ", "Mars%2FBase"));
        assertThat(browser.current()).as("unknown zone").isEmpty();

        request(new Cookie("TORG_TZ", "%E0%A4%A"));
        assertThat(browser.current()).as("malformed encoding").isEmpty();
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
