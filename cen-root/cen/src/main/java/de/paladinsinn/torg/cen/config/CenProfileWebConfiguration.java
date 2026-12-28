/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.profile.OwnAccountClosedInterceptor;
import de.paladinsinn.torg.core.security.web.RoleScopeNames;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Optional;

/**
 * Wires the profile pages of {@code torg-security} into the web UI of CEN (ADR-064, ADR-065): the names of
 * the factions in the roles, and the end of the session with the own account.
 */
@Configuration(proxyBeanMethods = false)
public class CenProfileWebConfiguration {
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
