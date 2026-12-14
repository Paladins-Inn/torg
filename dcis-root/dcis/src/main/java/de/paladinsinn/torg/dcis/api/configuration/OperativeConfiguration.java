/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.service.OperativeService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free DCIS use cases with their driven adapters (hexagonal architecture, ADR-005, ADR-033).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ConfiguredCatalogReferenceAdapter.class)
public class OperativeConfiguration {
    /**
     * @return the clock used by the use cases.
     */
    @Bean
    public Clock dcisClock() {
        return Clock.systemUTC();
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter.
     */
    @Bean
    public JpaOperativePersistenceAdapter operativePersistenceAdapter(
            final OperativeRepository repository, final OperativeEntityMapper mapper) {
        return new JpaOperativePersistenceAdapter(repository, mapper);
    }

    /**
     * @param images the image use cases of the shared image function.
     * @return the adapter removing uploaded portraits.
     */
    @Bean
    public OperativePortraitPort operativePortraitPort(final ImageCommand images) {
        return new ImageBackedPortraitAdapter(images);
    }

    /**
     * @param persistence the persistence port.
     * @param catalog     the configured factions and cosms.
     * @param portraits   the portrait port.
     * @param dcisClock   the clock.
     * @return the operative use cases ({@code OperativeQuery}, {@code OperativeCommand}).
     */
    @Bean
    public OperativeService operativeService(
            final OperativePersistencePort persistence,
            final CatalogReferencePort catalog,
            final OperativePortraitPort portraits,
            final Clock dcisClock) {
        return new OperativeService(persistence, catalog, portraits, new OperativeNamingPolicy(),
                new OperativeProfilePolicy(), dcisClock);
    }
}
