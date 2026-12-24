/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaApiKeyPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.ApiKeyEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ApiKeyRepository;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaArbitrationPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaDebriefPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaHistoryPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaMissionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNoteToOperativesPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaReportPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfilePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.ArbitrationEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.UserProfileEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ArbitrationRepository;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileRepository;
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

    @Bean
    JpaMissionPersistenceAdapter missionPersistenceAdapter(
            final MissionRepository repository, final MissionEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaMissionPersistenceAdapter(repository, mapper, history);
    }

    @Bean
    JpaBriefingPersistenceAdapter briefingPersistenceAdapter(
            final BriefingRepository repository, final BriefingEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaBriefingPersistenceAdapter(repository, mapper, history);
    }

    @Bean
    JpaDebriefPersistenceAdapter debriefPersistenceAdapter(
            final DebriefRepository repository, final DebriefEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaDebriefPersistenceAdapter(repository, mapper, history);
    }

    @Bean
    JpaReportPersistenceAdapter reportPersistenceAdapter(
            final ReportRepository repository, final ReportEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaReportPersistenceAdapter(repository, mapper, history);
    }

    @Bean
    JpaNoteToOperativesPersistenceAdapter noteToOperativesPersistenceAdapter(
            final NoteToOperativesRepository repository, final NoteToOperativesEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaNoteToOperativesPersistenceAdapter(repository, mapper, history);
    }

    @Bean
    JpaArbitrationPersistenceAdapter arbitrationPersistenceAdapter(
            final ArbitrationRepository repository, final ArbitrationEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaArbitrationPersistenceAdapter(repository, mapper, history);
    }

    // --- User profiles (ADR-056) ---------------------------------------------------------------------------------

    @Bean
    JpaUserProfilePersistenceAdapter userProfilePersistenceAdapter(
            final UserProfileRepository repository, final UserProfileEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaUserProfilePersistenceAdapter(repository, mapper, history);
    }

    // --- API keys of the user profiles (ADR-061) -----------------------------------------------------------------

    @Bean
    JpaApiKeyPersistenceAdapter apiKeyPersistenceAdapter(
            final ApiKeyRepository repository, final ApiKeyEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaApiKeyPersistenceAdapter(repository, mapper, history);
    }
}
