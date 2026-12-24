/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class TorgTimeZoneResolverTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    private ZoneId resolve(UserTimeZoneProvider... providers) {
        return new TorgTimeZoneResolver(properties, List.of(providers)).resolveTimeZone(request);
    }

    @Test
    void withoutUserZoneAndCookieTheDefaultUtcApplies() {
        assertThat(resolve()).isEqualTo(ZoneId.of("UTC"));
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void theConfiguredDefaultZoneApplies() {
        properties.setTimeZone(BERLIN);
        request.setCookies(new Cookie("OTHER", "Asia%2FTokyo"));

        assertThat(resolve()).isEqualTo(BERLIN);
    }

    @Test
    void theZoneOfTheSignedInUserWinsOverTheBrowser() {
        request.setCookies(new Cookie("TORG_TZ", "Asia%2FTokyo"));

        assertThat(resolve(r -> Optional.of("Europe/Berlin"))).isEqualTo(BERLIN);
    }

    @Test
    void theFirstProviderWithAValidZoneWins() {
        assertThat(resolve(r -> Optional.empty(), r -> Optional.of("Nowhere/City"), r -> Optional.of("Asia/Tokyo"),
                r -> Optional.of("Europe/Berlin"))).isEqualTo(TOKYO);
    }

    @Test
    void anonymousVisitorsGetTheZoneOfTheBrowser() {
        request.setCookies(new Cookie("TORG_TZ", "Asia%2FTokyo"));

        assertThat(resolve(r -> Optional.empty())).isEqualTo(TOKYO);
    }

    @Test
    void anInvalidUserZoneFallsBackToTheBrowser() {
        request.setCookies(new Cookie("TORG_TZ", "Europe/Berlin"));

        assertThat(resolve(r -> Optional.of("not a zone"))).isEqualTo(BERLIN);
    }

    @Test
    void invalidOrMalformedBrowserZonesFallBackToTheDefault() {
        for (var value : new String[] {"Mars%2FBase", "%zz", "", "%2B02%3A00"}) {
            var other = new MockHttpServletRequest();
            other.setCookies(new Cookie("TORG_TZ", value));
            assertThat(new TorgTimeZoneResolver(properties, List.of()).resolveTimeZone(other)).as(value)
                    .isEqualTo(ZoneId.of("UTC"));
        }
    }

    @Test
    void theCookieNameCanBeConfigured() {
        properties.setTimeZoneCookieName("TZ2");
        request.setCookies(new Cookie("TORG_TZ", "Europe%2FBerlin"), new Cookie("TZ2", "Asia/Tokyo"));

        assertThat(resolve()).isEqualTo(TOKYO);
    }

    @Test
    void theZoneIsResolvedOncePerRequest() {
        var calls = new AtomicInteger();
        var resolver = new TorgTimeZoneResolver(properties, List.of(r -> {
            calls.incrementAndGet();
            return Optional.of("Asia/Tokyo");
        }));

        assertThat(resolver.resolveTimeZone(request)).isEqualTo(TOKYO);
        assertThat(resolver.resolveTimeZone(request)).isEqualTo(TOKYO);
        assertThat(calls).hasValue(1);
        assertThat(request.getAttribute(TorgTimeZoneResolver.REQUEST_ATTRIBUTE)).isEqualTo(TOKYO);
    }
}
