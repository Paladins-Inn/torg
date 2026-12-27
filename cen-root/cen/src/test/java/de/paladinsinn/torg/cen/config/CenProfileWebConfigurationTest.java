/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import de.paladinsinn.torg.core.security.web.RoleScopeNames;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The time zone of a new profile, the zone of the browser of the login request, the time zone of the pages of a
 * signed-in user, and the names of the factions in the roles (ADR-044, ADR-064).
 */
class CenProfileWebConfigurationTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private final LoginTimeZoneSource source = new CenProfileWebConfiguration().cenLoginTimeZoneSource(properties);

    @AfterEach
    void removeRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void thePagesOfASignedInUserHaveTheZoneOfTheProfile() {
        OwnProfiles profiles = mock(OwnProfiles.class);
        MockHttpServletRequest request = new MockHttpServletRequest();
        UserTimeZoneProvider zone = new CenProfileWebConfiguration().cenProfileTimeZone(profiles);

        assertThat(zone.timeZoneId(request)).isEmpty();
        when(profiles.find(request)).thenReturn(Optional.of(UserProfile.builder().timeZone("Europe/Berlin").build()));
        assertThat(zone.timeZoneId(request)).contains("Europe/Berlin");
    }

    @Test
    void theRolesNameTheFactionsAndAFactionWithoutATextKeepsItsSlug() {
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("faction.syn-named", Locale.GERMAN, "Synthetische Fraktion");
        RoleScopeNames names = new CenProfileWebConfiguration().cenFactionNames(messages);

        assertThat(names.nameOf("editor", "syn-named", Locale.GERMAN)).contains("Synthetische Fraktion");
        assertThat(names.nameOf("editor", "syn-unnamed", Locale.GERMAN)).isEmpty();
        assertThat(names.nameOf("other", "syn-named", Locale.GERMAN)).isEmpty();
    }

    @Test
    void aNewProfileGetsTheZoneOfTheBrowserElseTheDefaultZone() {
        assertThat(source.current()).isEmpty();

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertThat(source.current()).contains(properties.getTimeZone().getId());

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(properties.getTimeZoneCookieName(), "Europe%2FBerlin"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        assertThat(source.current()).contains("Europe/Berlin");
    }
}
