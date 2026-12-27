/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImagePersistencePort;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageService;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.core.content.image.persistence.ImageEntity;
import de.paladinsinn.torg.core.content.image.persistence.ImageEntityMapperImpl;
import de.paladinsinn.torg.core.content.image.persistence.ImageEntityRepository;
import de.paladinsinn.torg.core.content.image.persistence.JpaImagePersistenceAdapter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.Clock;

/**
 * Wires the shared image function (ADR-042). The entity and repository scans are registered in addition to those of
 * the application, so the application's own {@code @EntityScan}/{@code @EnableJpaRepositories} keep working.
 * The application includes {@code db/changelog/torg-images/torg-images.changelog.yaml} from its Liquibase master.
 */
@AutoConfiguration
@EnableConfigurationProperties(TorgImagesProperties.class)
@EntityScan(basePackageClasses = ImageEntity.class)
@EnableJpaRepositories(basePackageClasses = ImageEntityRepository.class)
public class TorgImagesAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    ImagePolicy torgImagePolicy(TorgImagesProperties properties) {
        return new ImagePolicy(properties.getMaxSize().toBytes());
    }

    @Bean
    @ConditionalOnMissingBean(ImagePersistencePort.class)
    JpaImagePersistenceAdapter torgImagePersistenceAdapter(ImageEntityRepository repository) {
        return new JpaImagePersistenceAdapter(repository, new ImageEntityMapperImpl());
    }

    @Bean
    @ConditionalOnMissingBean(ImageService.class)
    ImageService torgImageService(ImagePersistencePort persistence, ImagePolicy policy, ObjectProvider<Clock> clock) {
        return new ImageService(persistence, policy, clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * @param images the read use case of the images.
     * @return the resolver of the article image reference {@code image:<uuid>} (ADR-054).
     */
    @Bean
    @ConditionalOnMissingBean
    ImageArticleImageResolver torgImageArticleImageResolver(ImageQuery images) {
        return new ImageArticleImageResolver(images);
    }

    /** The REST endpoints, only in servlet web applications. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class WebConfiguration {
        @Bean
        @ConditionalOnMissingBean
        ImageController torgImageController(ImageService service, TorgImagesProperties properties,
                                            ObjectProvider<ImageCallerResolver> callers) {
            return new ImageController(service, service, properties,
                    callers.getIfAvailable(() -> ImageCallerResolver.PRINCIPAL_NAME));
        }
    }
}
