/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Minimal Spring Boot application for the persistence integration tests.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableDcisData
public class DcisDataTestApplication {
    @Bean
    JpaOperativePersistenceAdapter operativePersistenceAdapter(
            final OperativeRepository repository, final OperativeEntityMapper mapper) {
        return new JpaOperativePersistenceAdapter(repository, mapper);
    }
}
