/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.api.UserProfileApiController;
import de.paladinsinn.torg.core.security.api.UserProfileApiExceptionHandler;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.api.UserProfileHistoryChangesApiController;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the REST API of the user profiles (ADR-064) when {@code torg.security.api.enabled} is {@code true}, below
 * {@code torg.security.api.base-path}. The application secures the base path.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = TorgSecurityApiProperties.PREFIX, name = "enabled", havingValue = "true")
@EnableConfigurationProperties(TorgSecurityApiProperties.class)
public class TorgSecurityApiConfiguration {
    @Bean
    UserProfileApiMapper torgUserProfileApiMapper() {
        return Mappers.getMapper(UserProfileApiMapper.class);
    }

    @Bean
    UserProfileApiController torgUserProfileApiController(
            final UserProfileQuery query, final UserProfileCommand command, final AccountLifecycle lifecycle,
            final ProfileAccess access, final UserProfileApiMapper mapper, final SecurityCallerFactory callers,
            final ObjectProvider<TorgSecurityProperties> properties) {
        return new UserProfileApiController(query, command, lifecycle, access, mapper, callers,
                properties.getIfAvailable(TorgSecurityProperties::new).getProfile().getDrivethruKey().isEnabled());
    }

    @Bean
    UserProfileHistoryChangesApiController torgUserProfileHistoryChangesApiController(
            final ProfileHistoryChangeQuery query, final ProfileAccess access, final UserProfileApiMapper mapper,
            final SecurityCallerFactory callers) {
        return new UserProfileHistoryChangesApiController(query, access, mapper, callers);
    }

    @Bean
    UserProfileApiExceptionHandler torgUserProfileApiExceptionHandler() {
        return new UserProfileApiExceptionHandler();
    }
}
