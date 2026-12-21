/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaHistoryPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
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
    JpaHistoryPersistenceAdapter historyPersistenceAdapter(
            final HistoryEntryRepository repository, final HistoryEntryEntityMapper mapper) {
        return new JpaHistoryPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaOperativePersistenceAdapter operativePersistenceAdapter(
            final OperativeRepository repository, final OperativeEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaOperativePersistenceAdapter(repository, mapper, history);
    }

    @Bean
    JpaFactionPersistenceAdapter factionPersistenceAdapter(
            final FactionRepository repository, final FactionEntityMapper mapper,
            final OperativeRepository operatives, final JpaHistoryPersistenceAdapter history) {
        return new JpaFactionPersistenceAdapter(repository, mapper, operatives, history);
    }
}
