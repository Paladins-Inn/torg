/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.service.OperativeService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free operative use cases with their persistence adapter (constitution §III).
 */
@Configuration(proxyBeanMethods = false)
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
     * @param persistence the persistence port.
     * @param dcisClock   the clock.
     * @return the operative use cases ({@code OperativeQuery}, {@code OperativeCommand}).
     */
    @Bean
    public OperativeService operativeService(final OperativePersistencePort persistence, final Clock dcisClock) {
        return new OperativeService(persistence, new OperativeNamingPolicy(), dcisClock);
    }
}
