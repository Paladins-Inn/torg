/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPersistencePort;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationService;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.article.TorgArticlesAutoConfiguration;
import de.paladinsinn.torg.core.content.systeminformation.api.DefaultSystemInformationAuthorResolver;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationAuthorResolver;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationController;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapperImpl;
import de.paladinsinn.torg.core.content.systeminformation.persistence.JpaSystemInformationPersistenceAdapter;
import de.paladinsinn.torg.core.content.systeminformation.persistence.SystemInformationEntity;
import de.paladinsinn.torg.core.content.systeminformation.persistence.SystemInformationEntityMapperImpl;
import de.paladinsinn.torg.core.content.systeminformation.persistence.SystemInformationEntityRepository;
import de.paladinsinn.torg.core.content.systeminformation.web.DateOnlySystemInformationFormTimes;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormTimes;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.util.UUID;

/**
 * Wires the shared system information (ADR-059) when {@code torg.system-information.enabled} is {@code true}. The
 * entity and repository scans are added to those of the application, like the image function does (ADR-042). The
 * application includes {@code db/changelog/torg-system-information/torg-system-information.changelog.yaml} in its
 * schema master, places the shared fragments in its layout and admin pages, and secures the REST API and its admin
 * pages with the authority {@code torg.system-information.admin-authority}.
 */
@AutoConfiguration(after = TorgArticlesAutoConfiguration.class)
@ConditionalOnProperty(prefix = TorgSystemInformationProperties.PREFIX, name = "enabled", havingValue = "true")
@EnableConfigurationProperties(TorgSystemInformationProperties.class)
@EntityScan(basePackageClasses = SystemInformationEntity.class)
@EnableJpaRepositories(basePackageClasses = SystemInformationEntityRepository.class)
public class TorgSystemInformationAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    SystemInformationPolicy torgSystemInformationPolicy(final TorgSystemInformationProperties properties) {
        return new SystemInformationPolicy(properties.getLanguages(), properties.getDefaultLanguage(),
                properties.getMaxTextLength());
    }

    @Bean
    @ConditionalOnMissingBean(SystemInformationPersistencePort.class)
    JpaSystemInformationPersistenceAdapter torgSystemInformationPersistenceAdapter(
            final SystemInformationEntityRepository repository) {
        return new JpaSystemInformationPersistenceAdapter(repository, new SystemInformationEntityMapperImpl());
    }

    @Bean
    @ConditionalOnMissingBean
    SystemInformationBar torgSystemInformationBar(final ObjectProvider<SystemInformationQuery> query,
                                                  final ObjectProvider<ArticleRenderer> renderer,
                                                  final TorgSystemInformationProperties properties,
                                                  final ObjectProvider<Clock> clock) {
        return new SystemInformationBar(() -> query.getObject().findCurrent(),
                renderer.getIfAvailable(ArticleRenderer::new), properties.getDefaultLanguage(),
                properties.getCacheTtl(), clock.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    @ConditionalOnMissingBean(SystemInformationQuery.class)
    TransactionalSystemInformationUseCases torgSystemInformationUseCases(
            final SystemInformationPersistencePort persistence, final SystemInformationPolicy policy,
            final SystemInformationBar bar, final PlatformTransactionManager transactionManager,
            final ObjectProvider<Clock> clock, final ApplicationEventPublisher publisher) {
        var service = new SystemInformationService(persistence, policy, bar, clock.getIfAvailable(Clock::systemUTC),
                UUID::randomUUID);
        return new TransactionalSystemInformationUseCases(service, service, transactionManager, bar,
                publisher::publishEvent);
    }

    @Bean
    @ConditionalOnMissingBean
    SystemInformationToastListener torgSystemInformationToastListener(final ApplicationEventPublisher publisher) {
        return new SystemInformationToastListener(publisher);
    }

    @Bean
    @ConditionalOnMissingBean
    SystemInformationAuthorResolver torgSystemInformationAuthorResolver() {
        return new DefaultSystemInformationAuthorResolver();
    }

    @Bean
    @ConditionalOnMissingBean
    SystemInformationFormTimes torgSystemInformationFormTimes() {
        return new DateOnlySystemInformationFormTimes();
    }

    @Bean
    @ConditionalOnMissingBean
    SystemInformationViews torgSystemInformationViews(final ObjectProvider<ArticleRenderer> renderer,
                                                      final SystemInformationPolicy policy,
                                                      final SystemInformationFormTimes times,
                                                      final ObjectProvider<Clock> clock) {
        return new SystemInformationViews(renderer.getIfAvailable(ArticleRenderer::new), policy, times,
                clock.getIfAvailable(Clock::systemUTC));
    }

    /** The REST API, only in servlet web applications. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class WebConfiguration {
        @Bean
        @ConditionalOnMissingBean
        SystemInformationController torgSystemInformationController(
                final SystemInformationQuery query, final SystemInformationCommand command,
                final TorgSystemInformationProperties properties, final ObjectProvider<Clock> clock,
                final SystemInformationAuthorResolver authors) {
            return new SystemInformationController(query, command, new SystemInformationDtoMapperImpl(),
                    properties, clock.getIfAvailable(Clock::systemUTC), authors);
        }
    }
}
