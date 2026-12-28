/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import de.paladinsinn.torg.core.security.web.RoleScopeNames;
import de.paladinsinn.torg.core.security.web.UserProfileApiKeyPagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesExceptionHandler;
import de.paladinsinn.torg.core.security.web.UserProfileToastListener;
import de.paladinsinn.torg.core.security.web.UserProfileViews;
import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Registers the shared profile pages (ADR-064) when {@code torg.security.web.enabled} is {@code true}: the controllers
 * below {@code torg.security.web.base-path}, their error pages, and the view models. The application provides the
 * layout template ({@code torg.security.web.layout-view}), adds {@code src/main/resources/torg-jte} of
 * {@code torg-security} to its JTE sources, and secures the base path.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = TorgSecurityWebProperties.PREFIX, name = "enabled", havingValue = "true")
@EnableConfigurationProperties(TorgSecurityWebProperties.class)
public class TorgSecurityWebConfiguration {
    @Bean
    UserProfileWebSettings torgUserProfileWebSettings(final TorgSecurityWebProperties properties,
                                                      final ObjectProvider<TorgSecurityProperties> securityProperties) {
        TorgSecurityProperties security = securityProperties.getIfAvailable(TorgSecurityProperties::new);
        return new UserProfileWebSettings(properties.getBasePath(), properties.getLayoutView(),
                properties.getLoginPath(), properties.getApiKeyHeader(), properties.getDiscordLinkCommand(),
                properties.getPageSize(), properties.getDiscordLink().isEnabled(),
                security.getProfile().getDrivethruKey().isEnabled(), properties.getViewSwitch().isEnabled(),
                properties.getApiKeys().isEnabled(), properties.getNotificationChannel().isEnabled(),
                properties.getPublicVisibility().isEnabled());
    }

    @Bean
    @SuppressWarnings("java:S107") // the view models combine the policies, the settings, and the time
    UserProfileViews torgUserProfileViews(final ProfileAccess access, final ApiKeyLifetime lifetime,
                                          final UserProfileWebSettings settings, final UserTime time,
                                          final ObjectProvider<ProfileExtension> extensions,
                                          final ObjectProvider<Clock> clock,
                                          final ObjectProvider<MessageSource> messages,
                                          final ObjectProvider<RoleScopeNames> scopeNames) {
        return new UserProfileViews(access, lifetime, settings, time, extensions.orderedStream().toList(),
                clock.getIfAvailable(Clock::systemUTC), messages.getIfAvailable(),
                scopeNames.getIfAvailable(() -> RoleScopeNames.NONE));
    }

    @Bean
    @SuppressWarnings("java:S107") // the controller uses the ports of the profiles, the link, and the lifecycle
    UserProfilePagesController torgUserProfilePagesController(
            final UserProfileQuery query, final UserProfileCommand command, final DiscordLink discord,
            final AccountLifecycle lifecycle, final ProfileAccess access, final SecurityCallerFactory callers,
            final UserProfileViews views, final UserProfileWebSettings settings) {
        return new UserProfilePagesController(query, command, discord, lifecycle, access, callers, views, settings);
    }

    @Bean
    @ConditionalOnProperty(prefix = TorgSecurityWebProperties.PREFIX, name = "api-keys.enabled", havingValue = "true",
            matchIfMissing = true)
    @SuppressWarnings("java:S107") // the controller uses the ports of the keys and the profiles
    UserProfileApiKeyPagesController torgUserProfileApiKeyPagesController(
            final ApiKeyQuery query, final ApiKeyCommand command, final UserProfileQuery profiles,
            final ProfileAccess access, final SecurityCallerFactory callers, final UserProfileViews views,
            final UserProfileWebSettings settings, final UserTime time) {
        return new UserProfileApiKeyPagesController(query, command, profiles, access, callers, views, settings, time);
    }

    @Bean
    UserProfilePagesExceptionHandler torgUserProfilePagesExceptionHandler(final UserProfileWebSettings settings) {
        return new UserProfilePagesExceptionHandler(settings);
    }

    /** The toasts about the changes of a profile, for the user who made them (ADR-024). */
    @Bean
    UserProfileToastListener torgUserProfileToastListener(final ApplicationEventPublisher publisher) {
        return new UserProfileToastListener(publisher::publishEvent);
    }

    /**
     * The own profile of the signed-in user in the current request, for example for the name on the profile button of
     * the layout; it is read at most once per request.
     */
    @Bean
    OwnProfiles torgOwnProfiles(final SecurityCallerFactory callers, final UserProfileQuery query) {
        return new OwnProfiles(callers, query);
    }
}
