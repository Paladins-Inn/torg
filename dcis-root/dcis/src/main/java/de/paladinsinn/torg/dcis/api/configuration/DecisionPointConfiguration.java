/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointAssignmentPort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionXpPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.service.DecisionPointEvaluationService;
import de.paladinsinn.torg.dcis.application.service.DecisionPointService;
import de.paladinsinn.torg.dcis.application.service.FactionXpService;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaDecisionPointAssignmentAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaDecisionPointPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionXpPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.FactionXpEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionXpAccountRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointPolicy;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free use cases of the decision points of the campaign and of the XP accounts of the factions
 * with their driven adapters (ADR-062, hexagonal architecture, ADR-005). Each service is the only implementation of its
 * driving ports, so the ports stay injectable by type. The clock, the history use cases, the faction persistence, and
 * the reference lists come from {@link OperativeConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
public class DecisionPointConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of a change.
     * @return the persistence adapter of the decision points.
     */
    @Bean
    public JpaDecisionPointPersistenceAdapter decisionPointPersistenceAdapter(
            final DecisionPointRepository repository, final DecisionPointEntityMapper mapper,
            final HistoryPersistencePort history) {
        return new JpaDecisionPointPersistenceAdapter(repository, mapper, history);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of a change.
     * @return the persistence adapter of the XP accounts of the factions.
     */
    @Bean
    public JpaFactionXpPersistenceAdapter factionXpPersistenceAdapter(
            final FactionXpAccountRepository repository, final FactionXpEntityMapper mapper,
            final HistoryPersistencePort history) {
        return new JpaFactionXpPersistenceAdapter(repository, mapper, history);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param entityManager the shared entity manager for the native queries.
     * @param missions      the repository of the missions.
     * @param missionMapper the mapper of the missions.
     * @param reports       the repository of the reports.
     * @param reportMapper  the mapper of the reports.
     * @param notes         the repository of the notes to operatives.
     * @param noteMapper    the mapper of the notes to operatives.
     * @return the adapter of the computed assignment and the evaluation of decision points.
     */
    @Bean
    public JpaDecisionPointAssignmentAdapter decisionPointAssignmentAdapter(
            final EntityManager entityManager,
            final MissionRepository missions, final MissionEntityMapper missionMapper,
            final ReportRepository reports, final ReportEntityMapper reportMapper,
            final NoteToOperativesRepository notes, final NoteToOperativesEntityMapper noteMapper) {
        return new JpaDecisionPointAssignmentAdapter(entityManager, missions, missionMapper, reports, reportMapper,
                notes, noteMapper);
    }

    /**
     * @param persistence the persistence of the decision points.
     * @param factions    the persistence of the factions, for the ids of the factions of a rating.
     * @param accounts    the persistence of the XP accounts.
     * @param catalog     the known factions.
     * @param history     the history use cases.
     * @param dcisClock   the clock.
     * @return the use cases of the decision points ({@code DecisionPointQuery}, {@code DecisionPointCommand}).
     */
    @Bean
    public DecisionPointService decisionPointService(
            final DecisionPointPersistencePort persistence,
            final FactionPersistencePort factions,
            final FactionXpPersistencePort accounts,
            final CatalogReferencePort catalog,
            final HistoryService history,
            final Clock dcisClock) {
        return new DecisionPointService(persistence, factions, accounts, catalog, new DecisionPointPolicy(), history,
                new EnglishHistoryTextAdapter(), dcisClock);
    }

    /**
     * @param points      the persistence of the decision points.
     * @param assignments the computed assignment and the evaluation.
     * @return the evaluation of the decision points ({@code DecisionPointEvaluationQuery}).
     */
    @Bean
    public DecisionPointEvaluationService decisionPointEvaluationService(
            final DecisionPointPersistencePort points, final DecisionPointAssignmentPort assignments) {
        return new DecisionPointEvaluationService(points, assignments);
    }

    /**
     * @param factions  the persistence of the factions.
     * @param accounts  the persistence of the XP accounts.
     * @param history   the history use cases.
     * @param dcisClock the clock.
     * @return the use cases of the XP accounts of the factions ({@code FactionXpQuery}, {@code FactionXpCommand}).
     */
    @Bean
    public FactionXpService factionXpService(
            final FactionPersistencePort factions,
            final FactionXpPersistencePort accounts,
            final HistoryService history,
            final Clock dcisClock) {
        return new FactionXpService(factions, accounts, history, new EnglishHistoryTextAdapter(), dcisClock);
    }
}
