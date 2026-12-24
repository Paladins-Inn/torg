/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.ArbitrationEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.ArbitrationRepository;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaArbitrationPersistenceAdapterTest {
    private ArbitrationRepository repository;
    private HistoryPersistencePort history;
    private JpaArbitrationPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(ArbitrationRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaArbitrationPersistenceAdapter(repository, new ArbitrationEntityMapperImpl(), history);
        when(repository.activeProfileNames(any())).thenReturn(List.<Object[]>of(
                new Object[]{COMMANDER, "SYN Commander"}, new Object[]{ORGA, "SYN Orga"},
                new Object[]{PLAYER_A, "SYN Player A"}));
    }

    @Test
    void requiresAllCollaborators() {
        ArbitrationEntityMapperImpl mapper = new ArbitrationEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaArbitrationPersistenceAdapter(null, mapper, history));
        assertThatNullPointerException()
                .isThrownBy(() -> new JpaArbitrationPersistenceAdapter(repository, null, history));
        assertThatNullPointerException()
                .isThrownBy(() -> new JpaArbitrationPersistenceAdapter(repository, mapper, null));
    }

    @Test
    void findsAnArbitrationByIdWithTheNamesOfTheActiveProfiles() {
        de.paladinsinn.torg.dcis.data.model.Arbitration stored = entity(UUID.randomUUID());
        when(repository.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThat(adapter.findById(stored.getId())).hasValueSatisfying(arbitration -> {
            assertThat(arbitration.getName()).isEqualTo("Syn Arbitration");
            assertThat(arbitration.getVersion()).isEqualTo(4);
            assertThat(arbitration.getSubject()).isEqualTo(ArbitrationSubject.blocklistEntry(
                    stored.getSubjectId(), PLAYER_A, PLAYER_B));
            assertThat(arbitration.getJudgeName()).isEqualTo("SYN Commander");
            assertThat(arbitration.getStartedByName()).isEqualTo("SYN Orga");
            // The name of an inactive profile is unknown.
            assertThat(arbitration.getParties()).extracting(ArbitrationParty::getName)
                    .containsExactlyInAnyOrder("SYN Player A", null);
            assertThat(arbitration.getBlocklist()).containsExactly(ArbitrationBlock.of(PLAYER_A, PLAYER_B, null));
            assertThat(arbitration.getBlocklist().iterator().next().addedBy()).isEqualTo(COMMANDER);
        });
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTheNewestFirstThenByIdAndKeepsThePageData() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(1, 2,
                Sort.by(Sort.Direction.DESC, "created").and(Sort.by("id")));
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), pageable, 3));

        Page<Arbitration> page = adapter.search(ArbitrationFilter.active(), PLAYER_A, new PageRequest(1, 2));

        assertThat(page.content()).extracting(Arbitration::getName).containsExactly("Syn Arbitration");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    void findsTheActiveArbitrationsOfAJudgeAndNothingForAnEmptyResult() {
        de.paladinsinn.torg.dcis.data.model.Arbitration stored = entity(UUID.randomUUID());
        when(repository.findByJudgeAndDeletedIsNullAndJudgmentIsNullOrderByCreatedAscIdAsc(COMMANDER))
                .thenReturn(List.of(stored));
        when(repository.findByJudgeAndDeletedIsNullAndJudgmentIsNullOrderByCreatedAscIdAsc(PLAYER_B))
                .thenReturn(List.of());

        assertThat(adapter.findActiveByJudge(COMMANDER)).extracting(Arbitration::getId).containsExactly(stored.getId());
        assertThat(adapter.findActiveByJudge(PLAYER_B)).isEmpty();
        verify(repository, never()).activeProfileNames(Collections.emptySet());
    }

    @Test
    void findsActiveBlocksWithoutAskingForAnEmptyCollection() {
        de.paladinsinn.torg.dcis.data.model.ArbitrationBlock block = new de.paladinsinn.torg.dcis.data.model.ArbitrationBlock();
        block.setFirst(PLAYER_A);
        block.setSecond(PLAYER_B);
        when(repository.findActiveBlocksOf(List.of(PLAYER_A))).thenReturn(List.of(block));

        assertThat(adapter.findActiveBlocksOf(List.of(PLAYER_A))).containsExactly(ArbitrationBlock.of(PLAYER_A, PLAYER_B, null));
        assertThat(adapter.findActiveBlocksOf(List.of())).isEmpty();
        verify(repository, never()).findActiveBlocksOf(List.of());
    }

    @Test
    void readsTheLastAssignmentsWithoutAskingForNoJudges() {
        when(repository.lastAssignments(List.of(COMMANDER))).thenReturn(List.<Object[]>of(
                new Object[]{COMMANDER, BASE}));

        assertThat(adapter.lastJudgeAssignments(List.of(COMMANDER))).containsOnly(
                org.assertj.core.api.Assertions.entry(COMMANDER, BASE));
        assertThat(adapter.lastJudgeAssignments(List.of())).isEmpty();
        verify(repository, never()).lastAssignments(List.of());
    }

    @Test
    void savesANewArbitrationAndAppendsTheEntryOfTheChangeAfterIt() {
        Arbitration arbitration = arbitration(UUID.randomUUID());
        when(repository.findById(arbitration.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(HistoryOwnerType.ARBITRATION, arbitration.getId(), ORGA, "Created arbitration");

        Arbitration saved = adapter.save(arbitration, entry);

        InOrder order = inOrder(repository, history);
        order.verify(repository).saveAndFlush(any());
        order.verify(history).append(entry);
        assertThat(saved.getId()).isEqualTo(arbitration.getId());
        assertThat(saved.getStartedByName()).isEqualTo("SYN Orga");
    }

    @Test
    void savesAnArbitrationWithoutIdAsNew() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Arbitration saved = adapter.save(arbitration(null), entry(HistoryOwnerType.ARBITRATION, ORGA, ORGA, "Created"));

        assertThat(saved.getName()).isEqualTo("Syn Arbitration");
        verify(repository, never()).findById(any());
    }

    @Test
    void updatesTheStoredArbitrationWhenTheVersionMatchesOrIsMissing() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Arbitration stored = entity(id);
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(stored)).thenReturn(stored);

        Arbitration saved = adapter.save(arbitration(id).toBuilder().version(4).name("Syn Renamed")
                .created(BASE.plusDays(3)).build(), entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Modified"));
        adapter.save(arbitration(id).toBuilder().version(null).name("Syn Again").build(),
                entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Modified"));

        assertThat(stored.getVersion()).isEqualTo(4);
        assertThat(stored.getCreated()).isEqualTo(BASE.minusDays(1));
        assertThat(stored.getName()).isEqualTo("Syn Again");
        assertThat(saved.getName()).isEqualTo("Syn Renamed");
        verify(history, org.mockito.Mockito.times(2)).append(any());
    }

    @Test
    void refusesAnOutdatedVersionWithoutStoringTheEntry() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(entity(id)));

        assertThatThrownBy(() -> adapter.save(arbitration(id).toBuilder().version(3).build(),
                entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Modified")))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, changed -> {
                    assertThat(changed.getType()).isEqualTo(HistoryOwnerType.ARBITRATION);
                    assertThat(changed.getId()).isEqualTo(id);
                });
        verify(repository, never()).saveAndFlush(any());
        verify(history, never()).append(any());
    }

    @Test
    void translatesALockingFailureOfTheDatabase() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(entity(id)));
        when(repository.saveAndFlush(any())).thenThrow(new ObjectOptimisticLockingFailureException(
                de.paladinsinn.torg.dcis.data.model.Arbitration.class, id));

        assertThatThrownBy(() -> adapter.save(arbitration(id).toBuilder().version(4).build(),
                entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Modified")))
                .isInstanceOf(ConcurrentChangeException.class);
        verify(history, never()).append(any());
    }

    private static Arbitration arbitration(final UUID id) {
        return Arbitration.builder().id(id).created(BASE).modified(BASE).name("Syn Arbitration")
                .subject(ArbitrationSubject.debrief(UUID.randomUUID())).claim("Synthetic claim.").startedBy(ORGA)
                .party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT)).build();
    }

    private static de.paladinsinn.torg.dcis.data.model.Arbitration entity(final UUID id) {
        de.paladinsinn.torg.dcis.data.model.Arbitration entity = new de.paladinsinn.torg.dcis.data.model.Arbitration();
        entity.setId(id);
        entity.setVersion(4);
        entity.setCreated(BASE.minusDays(1));
        entity.setName("Syn Arbitration");
        entity.setSubjectType(de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType.BLOCKLIST_ENTRY);
        entity.setSubjectId(UUID.randomUUID());
        entity.setSubjectFirst(PLAYER_A);
        entity.setSubjectSecond(PLAYER_B);
        entity.setClaim("Synthetic claim.");
        entity.setJudge(COMMANDER);
        entity.setJudgeAssignedAt(OffsetDateTime.from(BASE));
        entity.setStartedBy(ORGA);
        de.paladinsinn.torg.dcis.data.model.ArbitrationParty known = new de.paladinsinn.torg.dcis.data.model.ArbitrationParty();
        known.setProfile(PLAYER_A);
        known.setRole(ArbitrationPartyRole.CLAIMANT);
        de.paladinsinn.torg.dcis.data.model.ArbitrationParty unknown = new de.paladinsinn.torg.dcis.data.model.ArbitrationParty();
        unknown.setProfile(PLAYER_B);
        unknown.setRole(ArbitrationPartyRole.RESPONDENT);
        entity.setParties(new java.util.LinkedHashSet<>(List.of(known, unknown)));
        de.paladinsinn.torg.dcis.data.model.ArbitrationBlock block = new de.paladinsinn.torg.dcis.data.model.ArbitrationBlock();
        block.setFirst(PLAYER_A);
        block.setSecond(PLAYER_B);
        block.setAddedBy(COMMANDER);
        entity.setBlocklist(new java.util.LinkedHashSet<>(List.of(block)));
        return entity;
    }
}
