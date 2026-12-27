/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.profile;

import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The user profiles in the web UI of the Torg Codex (ADR-044, ADR-064): the time zone of a new profile from the
 * browser cookie, the time zone of the web UI from the profile, and the reader layout of the profile pages.
 */
class ProfileWebTest {
    private final SecurityCallerFactory callers = new SecurityCallerFactory(
            new RoleCatalogue(List.of("admin", "chief-editor"), Map.of("editors", "ROLE_EDITOR_")));
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    private static void request(final Cookie... cookies) {
        var request = new MockHttpServletRequest();
        if (cookies.length > 0) {
            request.setCookies(cookies);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void theBrowserCookieGivesTheZoneOfANewProfile() {
        var zone = new BrowserTimeZone(new TorgI18nProperties());

        assertThat(zone.current()).isEmpty();
        request();
        assertThat(zone.current()).isEmpty();
        request(new Cookie("other", "x"), new Cookie("TORG_TZ", "Europe%2FBerlin"));
        assertThat(zone.current()).contains("Europe/Berlin");
        request(new Cookie("TORG_TZ", "Mars%2FOlympus"));
        assertThat(zone.current()).isEmpty();
        request(new Cookie("TORG_TZ", "%E0%A4%A"));
        assertThat(zone.current()).isEmpty();
        request(new Cookie("other", "x"));
        assertThat(zone.current()).isEmpty();
    }

    @Test
    void theProfileGivesTheZoneOfTheWebUi() {
        var provider = new ProfileTimeZoneProvider(callers, profiles);
        var request = new MockHttpServletRequest();

        assertThat(provider.timeZoneId(request)).isEmpty();
        verifyNoInteractions(profiles);

        SecurityContextHolder.getContext().setAuthentication(oidcBearer());
        when(profiles.findOwn(any())).thenReturn(Optional.of(UserProfile.newFor(UUID.randomUUID(),
                new UserProfile.Identity("https://issuer.test", "s"), "quinn", null, null, Set.of(), "Europe/Berlin",
                Clock.systemUTC())));
        assertThat(provider.timeZoneId(request)).contains("Europe/Berlin");

        when(profiles.findOwn(any())).thenThrow(new IllegalStateException("database"));
        // The profile is read once per request, so the failure shows in the next one.
        assertThat(provider.timeZoneId(new MockHttpServletRequest())).isEmpty();
    }

    @Test
    void theProfilePagesUseTheNavigationOfTheReaderLayout() {
        NavContextViewModel fallback = ProfileLayout.nav();
        assertThat(fallback.signedIn()).isFalse();

        request();
        assertThat(ProfileLayout.nav().activeArea()).isNull();

        CodexViewMapper mapper = mock(CodexViewMapper.class);
        NavContextViewModel nav = NavContextViewModel.create(null, true);
        when(mapper.toNavContext(isNull(), any())).thenReturn(nav);
        var context = new GenericWebApplicationContext();
        context.registerBean(CodexViewMapper.class, () -> mapper);
        context.refresh();
        var withContext = new MockHttpServletRequest();
        withContext.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(withContext));
        assertThat(ProfileLayout.nav()).isSameAs(nav);

        var empty = new GenericWebApplicationContext();
        empty.refresh();
        withContext.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, empty);
        assertThat(ProfileLayout.nav().signedIn()).isFalse();
    }

    @Test
    void theConfigurationWiresBothSources() {
        var configuration = new CodexProfileConfiguration();

        assertThat(configuration.codexLoginTimeZoneSource(new TorgI18nProperties())).isInstanceOf(BrowserTimeZone.class);
        assertThat(configuration.codexProfileTimeZoneProvider(callers, profiles)).isNotNull();
    }

    private static org.springframework.security.core.Authentication oidcBearer() {
        var jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("t").header("alg", "none")
                .subject("s").claim("iss", "https://issuer.test").build();
        return new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwt,
                List.of(), "quinn");
    }

    @Test
    void readersWithoutIdentityHaveNoProfileZone() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("reader", null, "ROLE_x"));

        assertThat(new ProfileTimeZoneProvider(callers, profiles).timeZoneId(new MockHttpServletRequest())).isEmpty();
        verifyNoInteractions(profiles);
    }
}
