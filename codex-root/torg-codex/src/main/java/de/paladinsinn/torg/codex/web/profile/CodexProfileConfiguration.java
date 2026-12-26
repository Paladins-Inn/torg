/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.profile;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The user profiles of torg-security in the web UI of the Torg Codex (ADR-044, ADR-064): the time zone of a new
 * profile from the browser, and the time zone of the web UI from the profile. Active with the profile {@code sso}
 * ({@code torg.security.enabled}).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "torg.security", name = "enabled", havingValue = "true")
public class CodexProfileConfiguration {
    @Bean
    LoginTimeZoneSource codexLoginTimeZoneSource(final TorgI18nProperties properties) {
        return new BrowserTimeZone(properties);
    }

    @Bean
    ProfileTimeZoneProvider codexProfileTimeZoneProvider(final SecurityCallerFactory callers,
                                                         final UserProfileQuery profiles) {
        return new ProfileTimeZoneProvider(callers, profiles);
    }
}
