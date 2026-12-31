/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import de.paladinsinn.torg.dcis.application.port.out.FieldCipherPort;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaArbitrationPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingHandlerBlockAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaDebriefPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFormerProfileAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaHistoryPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaMissionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNewsConsentEvidenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNewsConsentRepeatAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNoteToOperativesPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaProfileReferenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaReportPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfileExtensionAdapter;
import de.paladinsinn.torg.dcis.data.mapper.ArbitrationEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.BriefingHandlerBlockEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NewsConsentEvidenceEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ArbitrationRepository;
import de.paladinsinn.torg.dcis.data.repository.BriefingHandlerBlockRepository;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NewsConsentEvidenceRepository;
import de.paladinsinn.torg.dcis.data.repository.NewsConsentRepeatRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileBlacklistRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileCommanderFactionRepository;
import jakarta.persistence.EntityManager;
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

    /** Stands for the field encryption of torg-security, which the application dcis provides (ADR-009, ADR-064). */
    @Bean
    FieldCipherPort fieldCipherPort() {
        return new FieldCipherPort() {
            @Override
            public String encrypt(final String value) {
                return value == null ? null : "syn:" + new StringBuilder(value).reverse();
            }

            @Override
            public String decrypt(final String value) {
                return value == null ? null : new StringBuilder(value.substring("syn:".length())).reverse().toString();
            }
        };
    }

    @Bean
    JpaNewsConsentEvidenceAdapter newsConsentEvidenceAdapter(
            final NewsConsentEvidenceRepository repository, final NewsConsentEvidenceEntityMapper mapper) {
        return new JpaNewsConsentEvidenceAdapter(repository, mapper);
    }

    @Bean
    JpaNewsConsentRepeatAdapter newsConsentRepeatAdapter(final NewsConsentRepeatRepository repository) {
        return new JpaNewsConsentRepeatAdapter(repository);
    }

    @Bean
    JpaOperativePersistenceAdapter operativePersistenceAdapter(
            final OperativeRepository repository, final OperativeEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaOperativePersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaFactionPersistenceAdapter factionPersistenceAdapter(
            final FactionRepository repository, final FactionEntityMapper mapper,
            final OperativeRepository operatives, final JpaHistoryPersistenceAdapter history) {
        return new JpaFactionPersistenceAdapter(repository, mapper, operatives);
    }

    @Bean
    JpaMissionPersistenceAdapter missionPersistenceAdapter(
            final MissionRepository repository, final MissionEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaMissionPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaBriefingPersistenceAdapter briefingPersistenceAdapter(
            final BriefingRepository repository, final BriefingEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaBriefingPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaDebriefPersistenceAdapter debriefPersistenceAdapter(
            final DebriefRepository repository, final DebriefEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaDebriefPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaReportPersistenceAdapter reportPersistenceAdapter(
            final ReportRepository repository, final ReportEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaReportPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaNoteToOperativesPersistenceAdapter noteToOperativesPersistenceAdapter(
            final NoteToOperativesRepository repository, final NoteToOperativesEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaNoteToOperativesPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaArbitrationPersistenceAdapter arbitrationPersistenceAdapter(
            final ArbitrationRepository repository, final ArbitrationEntityMapper mapper,
            final JpaHistoryPersistenceAdapter history) {
        return new JpaArbitrationPersistenceAdapter(repository, mapper);
    }

    // --- The DCIS data of the shared user profiles (ADR-056, ADR-064) -------------------------------------------------

    @Bean
    JpaUserProfileExtensionAdapter userProfileExtensionAdapter(
            final UserProfileBlacklistRepository blacklists, final UserProfileCommanderFactionRepository factions) {
        return new JpaUserProfileExtensionAdapter(blacklists, factions);
    }

    @Bean
    JpaBriefingHandlerBlockAdapter briefingHandlerBlockAdapter(
            final BriefingHandlerBlockRepository repository, final BriefingHandlerBlockEntityMapper mapper) {
        return new JpaBriefingHandlerBlockAdapter(repository, mapper);
    }

    @Bean
    JpaProfileReferenceAdapter profileReferenceAdapter(final EntityManager entityManager) {
        return new JpaProfileReferenceAdapter(entityManager);
    }

    @Bean
    JpaFormerProfileAdapter formerProfileAdapter(final EntityManager entityManager) {
        return new JpaFormerProfileAdapter(entityManager);
    }
}
