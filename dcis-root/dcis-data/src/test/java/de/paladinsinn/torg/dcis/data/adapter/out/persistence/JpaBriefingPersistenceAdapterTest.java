/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.model.BriefingParticipant;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.registration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JpaBriefingPersistenceAdapterTest {
    private static final Sort EARLIEST_FIRST = Sort.by("date").and(Sort.by("id"));
    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc("ced").nullsLast(), Sort.Order.desc("date")).and(Sort.by("id"));

    private BriefingRepository repository;
    private HistoryPersistencePort history;
    private JpaBriefingPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(BriefingRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaBriefingPersistenceAdapter(repository, new BriefingEntityMapperImpl());
    }

    @Test
    void requiresAllCollaborators() {
        BriefingEntityMapperImpl mapper = new BriefingEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaBriefingPersistenceAdapter(null, mapper));
        assertThatNullPointerException()
                .isThrownBy(() -> new JpaBriefingPersistenceAdapter(repository, null));
    }

    @Test
    void findsBriefingsWithTheirTeamById() {
        UUID operative = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Briefing stored = entity(UUID.randomUUID(), operative);
        when(repository.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThat(adapter.findById(stored.getId())).hasValueSatisfying(briefing -> {
            assertThat(briefing.getCommander()).isEqualTo(COMMANDER);
            assertThat(briefing.getVersion()).isEqualTo(2);
            assertThat(briefing.getTeam()).extracting(OperativeParticipant::getOperative, OperativeParticipant::getStatus)
                    .containsExactly(tuple(operative, ParticipationStatus.CONFIRMED));
        });
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTheEarliestDateFirst() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 5, EARLIEST_FIRST);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID(), UUID.randomUUID())), pageable, 1));

        Page<Briefing> page = adapter.search(ALPHA, BriefingFilter.all(), PLAYER_A, new PageRequest(0, 5));

        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTheBriefingsOfPublishedMissionsTheEarliestDateFirst() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 5, EARLIEST_FIRST);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID(), UUID.randomUUID())), pageable, 1));

        Page<Briefing> page = adapter.searchOfPublishedMissions(ALPHA,
                new BriefingFilter(null, null, null, null, true, true), new PageRequest(0, 5));

        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pagesTheBriefingsOfAnOperativeTheLatestDateFirst() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(2, 1, LATEST_FIRST);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID(), UUID.randomUUID())), pageable, 3));

        Page<Briefing> page = adapter.findByParticipant(UUID.randomUUID(), true, null, new PageRequest(2, 1));

        assertThat(page.content()).hasSize(1);
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsTheBriefingsOfAMissionTheEarliestDateFirst() {
        when(repository.findAll(any(Specification.class), eq(EARLIEST_FIRST)))
                .thenReturn(List.of(entity(UUID.randomUUID(), UUID.randomUUID())));

        assertThat(adapter.findByMission(UUID.randomUUID(), ALPHA, null)).hasSize(1);
    }

    @Test
    void savesANewBriefingWithoutWritingHistory() {
        UUID operative = UUID.randomUUID();
        Briefing briefing = briefing(UUID.randomUUID(), ALPHA, COMMANDER, BASE,
                registration(operative, ParticipationStatus.TENTATIVE));
        when(repository.findById(briefing.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(HistoryOwnerType.BRIEFING, briefing.getId(), COMMANDER, "Created");

        Briefing saved = adapter.save(briefing);

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Briefing> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Briefing.class);
        verify(repository).saveAndFlush(stored.capture());
        // The history recorder writes the entry from the domain event of the use case (ADR-053).
        verifyNoInteractions(history);
        assertThat(stored.getValue().getTeam()).extracting(BriefingParticipant::getOperative,
                BriefingParticipant::getStatus).containsExactly(tuple(operative, ParticipationStatus.TENTATIVE));
        assertThat(saved.getId()).isEqualTo(briefing.getId());
    }

    @Test
    void updatesTheStoredBriefingAndItsTeamAndKeepsItsVersionAndCreationTime() {
        UUID id = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Briefing stored = entity(id, UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(stored)).thenReturn(stored);
        Briefing changed = briefing(UUID.randomUUID(), ALPHA, COMMANDER, BASE.plusDays(1),
                registration(other, ParticipationStatus.DECLINED)).toBuilder()
                .id(id).version(0).created(BASE.plusDays(9)).location("Synthetic table 2").build();

        adapter.save(changed);

        assertThat(stored.getVersion()).isEqualTo(2);
        assertThat(stored.getCreated()).isEqualTo(BASE);
        assertThat(stored.getLocation()).isEqualTo("Synthetic table 2");
        assertThat(stored.getTeam()).extracting(BriefingParticipant::getOperative).containsExactly(other);
    }

    @Test
    void savesABriefingWithoutIdAsNewOne() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        adapter.save(briefing(UUID.randomUUID(), ALPHA, COMMANDER, BASE).toBuilder().id(null).build());

        verify(repository, never()).findById(any());
    }

    private static de.paladinsinn.torg.dcis.data.model.Briefing entity(final UUID id, final UUID operative) {
        BriefingParticipant participant = new BriefingParticipant();
        participant.setOperative(operative);
        participant.setStatus(ParticipationStatus.CONFIRMED);
        de.paladinsinn.torg.dcis.data.model.Briefing entity = new de.paladinsinn.torg.dcis.data.model.Briefing();
        entity.setId(id);
        entity.setVersion(2);
        entity.setCreated(BASE);
        entity.setMission(UUID.randomUUID());
        entity.setFaction(ALPHA);
        entity.setCommander(COMMANDER);
        entity.setDate(BASE);
        entity.setLocation("Synthetic table");
        entity.setTeam(new LinkedHashSet<>(List.of(participant)));
        return entity;
    }
    @Test
    void findsEntriesByIdsForTheImagesOfTheTiles() {
        de.paladinsinn.torg.dcis.data.model.Briefing stored = entity(UUID.randomUUID(), UUID.randomUUID());
        when(repository.findAllById(List.of(stored.getId()))).thenReturn(List.of(stored));

        assertThat(adapter.findByIds(List.of(stored.getId())))
                .extracting(de.paladinsinn.torg.dcis.domain.model.Briefing::getId).containsExactly(stored.getId());
    }

}
