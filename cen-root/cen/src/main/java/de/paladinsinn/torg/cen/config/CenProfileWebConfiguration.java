/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.profile.OwnAccountClosedInterceptor;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.TimeZoneResolver;
import de.paladinsinn.torg.core.i18n.time.TorgTimeZoneResolver;
import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import de.paladinsinn.torg.core.security.web.RoleScopeNames;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Wires the profile pages of {@code torg-security} into the web UI of CEN (ADR-064, ADR-065): the time zone of a new
 * profile, the time zone of the pages, the names of the factions in the roles, and the end of the session with the own
 * account.
 */
@Configuration(proxyBeanMethods = false)
public class CenProfileWebConfiguration {
    /**
     * @param properties the configuration of {@code torg-i18n}.
     * @return the time zone of a profile that the first login creates: the zone of the browser of the login request, else
     *         the default zone (ADR-044).
     */
    @Bean
    public LoginTimeZoneSource cenLoginTimeZoneSource(final TorgI18nProperties properties) {
        TimeZoneResolver browser = new TorgTimeZoneResolver(properties, List.of());
        return () -> Optional.ofNullable(RequestContextHolder.getRequestAttributes())
                .map(ServletRequestAttributes.class::cast)
                .map(attributes -> browser.resolveTimeZone(attributes.getRequest())).map(ZoneId::getId);
    }

    /**
     * @param profiles the own profile of a request.
     * @return the time zone of the pages of a signed-in user: the zone of the own profile (ADR-044). A reader has none,
     *         so the zone of the browser applies.
     */
    @Bean
    public UserTimeZoneProvider cenProfileTimeZone(final OwnProfiles profiles) {
        return request -> profiles.find(request).map(UserProfile::getTimeZone);
    }

    /**
     * @param messages the texts of the UI.
     * @return the names of the factions for the roles {@code editor/<faction-slug>}: the text {@code faction.<slug>} of
     *         the faction navigation; a faction without a text shows its slug.
     */
    @Bean
    public RoleScopeNames cenFactionNames(final MessageSource messages) {
        return (family, scope, locale) -> EditorCallerFactory.EDITOR_ROLE.equals(family)
                ? Optional.ofNullable(messages.getMessage(CenFrames.FACTION + "." + scope, null, null, locale))
                : Optional.empty();
    }

    /**
     * @param signedOut the sign-out of CEN.
     * @return the registration of the sign-out after the own account was closed.
     */
    @Bean
    public WebMvcConfigurer cenOwnAccountClosed(final LogoutSuccessHandler signedOut) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(final InterceptorRegistry registry) {
                registry.addInterceptor(new OwnAccountClosedInterceptor(signedOut))
                        .addPathPatterns(OwnAccountClosedInterceptor.CLOSE);
            }
        };
    }
}
