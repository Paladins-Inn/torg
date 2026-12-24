/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.ArbitrationAssignmentService;
import de.paladinsinn.torg.dcis.application.service.ArbitrationBlacklistService;
import de.paladinsinn.torg.dcis.application.service.ArbitrationService;
import de.paladinsinn.torg.dcis.application.service.ArbitrationSubjects;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaArbitrationPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.ArbitrationEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ArbitrationRepository;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPolicy;
import de.paladinsinn.torg.dcis.domain.model.JudgeAssignmentPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wiring of the use cases of the arbitrations with their persistence adapter (ADR-060, ADR-005). The publisher of the
 * events and its listener live in {@link ArbitrationConfiguration}, which needs no persistence.
 */
@Configuration(proxyBeanMethods = false)
public class ArbitrationUseCaseConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of a change.
     * @return the persistence adapter of the arbitrations.
     */
    @Bean
    public JpaArbitrationPersistenceAdapter arbitrationPersistenceAdapter(
            final ArbitrationRepository repository, final ArbitrationEntityMapper mapper,
            final HistoryPersistencePort history) {
        return new JpaArbitrationPersistenceAdapter(repository, mapper, history);
    }

    /**
     * @param persistence the persistence of the arbitrations.
     * @param history     the history use cases.
     * @return the note of a new blacklist entry in the arbitrations whose judge it names.
     */
    @Bean
    public ArbitrationBlacklistService arbitrationBlacklistService(
            final ArbitrationPersistencePort persistence, final HistoryService history) {
        return new ArbitrationBlacklistService(persistence, history);
    }

    /**
     * @param persistence the persistence of the arbitrations.
     * @param profiles    the persistence of the user profiles.
     * @param history     the history use cases.
     * @param events      the publisher of the domain events.
     * @param dcisClock   the clock.
     * @return the automatic assignment of the preceding judge.
     */
    @Bean
    public ArbitrationAssignmentService arbitrationAssignmentService(
            final ArbitrationPersistencePort persistence, final UserProfilePersistencePort profiles,
            final HistoryService history, final DcisEventPort events, final Clock dcisClock) {
        return new ArbitrationAssignmentService(
                persistence, profiles, new JudgeAssignmentPolicy(), history, events, dcisClock);
    }

    /**
     * @param persistence the persistence of the arbitrations.
     * @param profiles    the persistence of the user profiles.
     * @param debriefs    the persistence of the debriefs.
     * @param briefings   the persistence of the briefings.
     * @param reports     the persistence of the reports.
     * @param operatives  the persistence of the operatives.
     * @param assignment  the automatic assignment of the preceding judge.
     * @param history     the history use cases.
     * @param events      the publisher of the domain events.
     * @param dcisClock   the clock.
     * @return the use cases of the arbitrations: the only implementation of the query and the command port.
     */
    @Bean
    public ArbitrationService arbitrationService(
            final ArbitrationPersistencePort persistence, final UserProfilePersistencePort profiles,
            final DebriefPersistencePort debriefs, final BriefingPersistencePort briefings,
            final ReportPersistencePort reports, final OperativePersistencePort operatives,
            final ArbitrationAssignmentService assignment, final HistoryService history,
            final DcisEventPort events, final Clock dcisClock) {
        return new ArbitrationService(persistence, profiles,
                new ArbitrationSubjects(persistence, debriefs, briefings, reports, operatives), assignment,
                new ArbitrationPolicy(), history, events, dcisClock);
    }
}
