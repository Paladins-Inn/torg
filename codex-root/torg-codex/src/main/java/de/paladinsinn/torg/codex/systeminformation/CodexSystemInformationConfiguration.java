/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationAuthorResolver;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;

import java.util.Optional;

/**
 * Beans of the Torg Codex around the system information of {@code torg-content} (ADR-059). The auto-configuration of
 * {@code torg-content} creates the use cases, the bar, and the REST API; this class adds the caller of the admin pages.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = TorgSystemInformationProperties.PREFIX, name = "enabled", havingValue = "true")
class CodexSystemInformationConfiguration {
    @Bean
    CodexSystemInformationCallers codexSystemInformationCallers(final TorgSystemInformationProperties properties,
                                                                final ObjectProvider<UserProfileQuery> profiles,
                                                                final ObjectProvider<SecurityCallerFactory> callers) {
        UserProfileQuery query = profiles.getIfAvailable();
        SecurityCallerFactory factory = callers.getIfAvailable();
        if (query == null || factory == null) {
            return new CodexSystemInformationCallers(properties);
        }
        return new CodexSystemInformationCallers(properties, authentication -> profileName(query, factory,
                authentication));
    }

    /**
     * The author of a message written through the REST API: the name of the user profile of the bearer token or the
     * profile API key, else the name of the login (ADR-059, ADR-064).
     */
    @Bean
    SystemInformationAuthorResolver codexSystemInformationAuthorResolver(final CodexSystemInformationCallers callers) {
        return callers::authorName;
    }

    static Optional<String> profileName(final UserProfileQuery query, final SecurityCallerFactory factory,
                                        final Authentication authentication) {
        try {
            return query.findOwn(factory.from(authentication)).map(UserProfile::getName);
        } catch (RuntimeException failure) {
            // The author falls back to the name of the login rather than failing the page.
            return Optional.empty();
        }
    }
}
