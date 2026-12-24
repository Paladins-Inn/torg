/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.mapper.FactionXpEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.FactionXpEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.model.DecisionPointFaction;
import de.paladinsinn.torg.dcis.data.model.FactionXpAccount;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionXpAccountRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The parts of the persistence of the decision points and XP accounts (ADR-062) that PostgreSQL cannot provoke in a
 * single thread: a change committed by another transaction while saving, the collaborators, the conversion of the
 * times of native queries, and the mapping of the faction rows. The queries run in {@code DecisionPointPersistenceIT}.
 */
class DecisionPointAdaptersTest {
    private final HistoryPersistencePort history = mock(HistoryPersistencePort.class);

    @Test
    void theAdaptersRequireAllCollaborators() {
        DecisionPointRepository points = mock(DecisionPointRepository.class);
        DecisionPointEntityMapper pointMapper = new DecisionPointEntityMapperImpl();
        FactionXpAccountRepository accounts = mock(FactionXpAccountRepository.class);
        FactionXpEntityMapper accountMapper = new FactionXpEntityMapperImpl();
        EntityManager em = mock(EntityManager.class);
        MissionRepository missions = mock(MissionRepository.class);
        MissionEntityMapper missionMapper = mock(MissionEntityMapper.class);
        ReportRepository reports = mock(ReportRepository.class);
        ReportEntityMapper reportMapper = mock(ReportEntityMapper.class);
        NoteToOperativesRepository notes = mock(NoteToOperativesRepository.class);
        NoteToOperativesEntityMapper noteMapper = mock(NoteToOperativesEntityMapper.class);

        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointPersistenceAdapter(null, pointMapper,
                history));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointPersistenceAdapter(points, null,
                history));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointPersistenceAdapter(points, pointMapper,
                null));
        assertThatNullPointerException().isThrownBy(() -> new JpaFactionXpPersistenceAdapter(null, accountMapper,
                history));
        assertThatNullPointerException().isThrownBy(() -> new JpaFactionXpPersistenceAdapter(accounts, null,
                history));
        assertThatNullPointerException().isThrownBy(() -> new JpaFactionXpPersistenceAdapter(accounts, accountMapper,
                null));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(null, missions,
                missionMapper, reports, reportMapper, notes, noteMapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(em, null,
                missionMapper, reports, reportMapper, notes, noteMapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(em, missions,
                null, reports, reportMapper, notes, noteMapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(em, missions,
                missionMapper, null, reportMapper, notes, noteMapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(em, missions,
                missionMapper, reports, null, notes, noteMapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(em, missions,
                missionMapper, reports, reportMapper, null, noteMapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaDecisionPointAssignmentAdapter(em, missions,
                missionMapper, reports, reportMapper, notes, null));
    }

    @Test
    void aDecisionPointChangedWhileSavingIsAConcurrentChange() {
        DecisionPointRepository repository = mock(DecisionPointRepository.class);
        when(repository.findById(any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new ObjectOptimisticLockingFailureException("syn", null));
        JpaDecisionPointPersistenceAdapter adapter = new JpaDecisionPointPersistenceAdapter(repository,
                new DecisionPointEntityMapperImpl(), history);
        DecisionPoint point = DecisionPoint.builder().id(UUID.randomUUID()).name("Syn").faction("syn-alpha").build();

        assertThatThrownBy(() -> adapter.save(point, entry(HistoryOwnerType.DECISION_POINT, point.getId(), ORGA,
                "Saved"))).isInstanceOfSatisfying(ConcurrentChangeException.class,
                error -> assertThat(error.getId()).isEqualTo(point.getId()));
        verify(history, never()).append(any());
    }

    @Test
    void anXpAccountChangedOrCreatedWhileSavingIsAConcurrentChange() {
        FactionXpAccountRepository repository = mock(FactionXpAccountRepository.class);
        when(repository.findById(any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("syn"))
                .thenThrow(new ObjectOptimisticLockingFailureException("syn", null));
        JpaFactionXpPersistenceAdapter adapter = new JpaFactionXpPersistenceAdapter(repository,
                new FactionXpEntityMapperImpl(), history);
        FactionXp account = FactionXp.empty(UUID.randomUUID(), "syn-alpha").book(1, CLOCK);
        HistoryEntry booked = entry(HistoryOwnerType.FACTION, account.getFaction(), ORGA, "Booked");

        assertThatThrownBy(() -> adapter.save(account, booked)).isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> adapter.save(account, booked)).isInstanceOf(ConcurrentChangeException.class);
        verify(history, never()).append(any());
    }

    @Test
    void theTimesOfNativeQueriesAreConvertedToUtc() {
        Instant instant = BASE.toInstant();

        assertThat(JpaDecisionPointAssignmentAdapter.time(BASE.withOffsetSameInstant(ZoneOffset.ofHours(2))))
                .isEqualTo(BASE);
        assertThat(JpaDecisionPointAssignmentAdapter.time(BASE.withOffsetSameInstant(ZoneOffset.ofHours(2)))
                .getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(JpaDecisionPointAssignmentAdapter.time(instant)).isEqualTo(BASE);
        assertThat(JpaDecisionPointAssignmentAdapter.time(Timestamp.from(instant))).isEqualTo(BASE);
        assertThatIllegalStateException().isThrownBy(() -> JpaDecisionPointAssignmentAdapter.time("2026-06-01"));
    }

    @Test
    void theSuccessLevelOfAnOperativeMayBeMissing() {
        assertThat(JpaDecisionPointAssignmentAdapter.outcome("GOOD")).isEqualTo(CampaignOutcome.GOOD);
        assertThat(JpaDecisionPointAssignmentAdapter.outcome(null)).isNull();
    }

    @Test
    void theFactionRowsCarryTheAwardsOfARatedPointOnly() {
        DecisionPointEntityMapper mapper = new DecisionPointEntityMapperImpl();
        de.paladinsinn.torg.dcis.data.model.DecisionPoint entity = new de.paladinsinn.torg.dcis.data.model.DecisionPoint();
        entity.getFactions().add(row("syn-beta", 2, null));
        entity.getFactions().add(row("syn-alpha", 1, 7));
        entity.getFactions().add(row("syn-gamma", null, null));

        assertThat(mapper.awards(entity)).isEmpty();
        entity.setRated(OffsetDateTime.now(CLOCK));
        assertThat(mapper.awards(entity)).containsExactly(new FactionAward("syn-alpha", 1, 7),
                new FactionAward("syn-beta", 2, 0));
        assertThat(mapper.factionSlugs(entity)).containsExactly("syn-alpha", "syn-beta", "syn-gamma");

        DecisionPoint rated = DecisionPoint.builder().faction("syn-alpha").faction("syn-beta")
                .awards(List.of(new FactionAward("syn-alpha", 3, 4))).build();
        assertThat(mapper.factionRows(rated)).extracting(DecisionPointFaction::getFaction, DecisionPointFaction::getXp,
                DecisionPointFaction::getBalanceAfter).containsExactly(
                org.assertj.core.groups.Tuple.tuple("syn-alpha", 3, 4),
                org.assertj.core.groups.Tuple.tuple("syn-beta", null, null));
        assertThat(mapper.toDomain(null)).isNull();
        assertThat(mapper.toEntity(null)).isNull();
        mapper.update(null, entity);
        assertThat(entity.getFactions()).hasSize(3);
    }

    @Test
    void anXpAccountMapsWithoutSlug() {
        FactionXpEntityMapper mapper = new FactionXpEntityMapperImpl();
        FactionXpAccount entity = mapper.toEntity(FactionXp.empty(UUID.randomUUID(), "syn-alpha").book(4, CLOCK));

        assertThat(entity.getBalance()).isEqualTo(4);
        assertThat(entity.getVersion()).isNull();
        assertThat(mapper.toDomain(entity).getSlug()).isNull();
        assertThat(mapper.toDomain(null)).isNull();
        assertThat(mapper.toEntity(null)).isNull();
        mapper.update(null, entity);
        assertThat(entity.getBalance()).isEqualTo(4);
        assertThat(entity).isEqualTo(entity).hasToString(entity.toString());
    }

    private static DecisionPointFaction row(final String faction, final Integer xp, final Integer balance) {
        DecisionPointFaction result = new DecisionPointFaction();
        result.setFaction(faction);
        result.setXp(xp);
        result.setBalanceAfter(balance);
        return result;
    }
}
