/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * The persistence of the shared security function (ADR-064), imported by the auto-configuration of torg-security. The
 * entity and repository scans of this package are added to those of the application, like the image function and the
 * system information of torg-content do (ADR-042, ADR-059), so an application with its own scans keeps them. The
 * adapters implement the driven ports unless the application provides its own.
 */
@Configuration(proxyBeanMethods = false)
@EntityScan(basePackageClasses = TorgUserProfileEntity.class)
@EnableJpaRepositories(basePackageClasses = TorgUserProfileRepository.class)
public class TorgSecurityPersistenceConfiguration {

    @Bean
    @ConditionalOnMissingBean(UserProfilePersistencePort.class)
    JpaUserProfilePersistenceAdapter torgUserProfilePersistenceAdapter(
            final TorgUserProfileRepository repository, final FieldEncryption encryption,
            final UserProfilePolicy policy, final Revisions revisions) {
        return new JpaUserProfilePersistenceAdapter(repository, new UserProfileEntityMapperImpl(), encryption,
                policy.extensions(), revisions);
    }

    @Bean
    @ConditionalOnMissingBean(ApiKeyPersistencePort.class)
    JpaApiKeyPersistenceAdapter torgApiKeyPersistenceAdapter(final TorgApiKeyRepository repository) {
        return new JpaApiKeyPersistenceAdapter(repository, new ApiKeyEntityMapperImpl());
    }

    @Bean
    @ConditionalOnMissingBean(LinkCodePersistencePort.class)
    JpaLinkCodePersistenceAdapter torgLinkCodePersistenceAdapter(final TorgLinkCodeRepository repository) {
        return new JpaLinkCodePersistenceAdapter(repository, new LinkCodeEntityMapperImpl());
    }

    @Bean
    @ConditionalOnMissingBean(ProfileHistoryPersistencePort.class)
    JpaProfileHistoryPersistenceAdapter torgProfileHistoryPersistenceAdapter(
            final TorgUserProfileHistoryRepository repository) {
        return new JpaProfileHistoryPersistenceAdapter(repository, new ProfileHistoryEntityMapperImpl());
    }

    @Bean
    @ConditionalOnMissingBean(ProfileChangeLogPort.class)
    JpaProfileChangeLogAdapter torgProfileChangeLogAdapter(final ChangeLog changeLog) {
        return new JpaProfileChangeLogAdapter(changeLog);
    }
}
