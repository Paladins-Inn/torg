/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BETA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaMissionPersistenceAdapterTest {
    private MissionRepository repository;
    private HistoryPersistencePort history;
    private JpaMissionPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(MissionRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaMissionPersistenceAdapter(repository, new MissionEntityMapperImpl(), history);
    }

    @Test
    void requiresAllCollaborators() {
        MissionEntityMapperImpl mapper = new MissionEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaMissionPersistenceAdapter(null, mapper, history));
        assertThatNullPointerException().isThrownBy(() -> new JpaMissionPersistenceAdapter(repository, null, history));
        assertThatNullPointerException().isThrownBy(() -> new JpaMissionPersistenceAdapter(repository, mapper, null));
    }

    @Test
    void findsMissionsByIdAndByIds() {
        de.paladinsinn.torg.dcis.data.model.Mission stored = entity(UUID.randomUUID());
        when(repository.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(repository.findAllById(List.of(stored.getId()))).thenReturn(List.of(stored));

        assertThat(adapter.findById(stored.getId())).hasValueSatisfying(mission -> {
            assertThat(mission.getName()).isEqualTo("Syn Mission");
            assertThat(mission.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
            assertThat(mission.getPeriod()).isEqualTo(Period.of(0, 2, 14));
            assertThat(mission.getVersion()).isEqualTo(4);
        });
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
        assertThat(adapter.findByIds(List.of(stored.getId()))).extracting(Mission::getId)
                .containsExactly(stored.getId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTheLatestStartFirstThenByNameAndId() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(1, 2,
                Sort.by(Sort.Direction.DESC, "start").and(Sort.by("name")).and(Sort.by("id")));
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), pageable, 3));

        Page<Mission> page = adapter.search(ALPHA, MissionFilter.all(), true, new PageRequest(1, 2));

        assertThat(page.content()).extracting(Mission::getName).containsExactly("Syn Mission");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    void savesANewMissionAndAppendsTheEntryOfTheChangeAfterIt() {
        Mission mission = mission("Syn Mission", BASE, true, ALPHA);
        when(repository.findById(mission.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created mission");

        Mission saved = adapter.save(mission, entry);

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Mission> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Mission.class);
        InOrder order = inOrder(repository, history);
        order.verify(repository).saveAndFlush(stored.capture());
        order.verify(history).append(entry);
        assertThat(stored.getValue().getId()).isEqualTo(mission.getId());
        assertThat(stored.getValue().getVersion()).isNull();
        assertThat(stored.getValue().getPeriod()).isEqualTo("P3M");
        assertThat(saved.getFactions()).containsExactly(ALPHA);
    }

    @Test
    void updatesTheStoredMissionAndKeepsItsVersionAndCreationTime() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Mission stored = entity(id);
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(stored)).thenReturn(stored);
        Mission changed = mission("Syn Renamed", BASE, false, BETA).toBuilder()
                .id(id).version(1).created(BASE.plusDays(3)).build();

        Mission saved = adapter.save(changed, entry(HistoryOwnerType.MISSION, id, ORGA, "Modified mission"));

        assertThat(stored.getVersion()).isEqualTo(4);
        assertThat(stored.getCreated()).isEqualTo(BASE.minusDays(1));
        assertThat(stored.getName()).isEqualTo("Syn Renamed");
        assertThat(stored.getFactions()).containsExactly(BETA);
        assertThat(saved.isPublished()).isFalse();
    }

    @Test
    void savesAMissionWithoutIdAsNewOne() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Mission saved = adapter.save(mission("Syn Mission", BASE, true, ALPHA).toBuilder().id(null).build(),
                entry(HistoryOwnerType.MISSION, UUID.randomUUID(), ORGA, "Created mission"));

        assertThat(saved.getName()).isEqualTo("Syn Mission");
        verify(repository, never()).findById(any());
    }

    private static de.paladinsinn.torg.dcis.data.model.Mission entity(final UUID id) {
        de.paladinsinn.torg.dcis.data.model.Mission entity = new de.paladinsinn.torg.dcis.data.model.Mission();
        entity.setId(id);
        entity.setVersion(4);
        entity.setCreated(BASE.minusDays(1));
        entity.setModified(BASE);
        entity.setName("Syn Mission");
        entity.setDescription("Synthetic description.");
        entity.setFactions(new java.util.LinkedHashSet<>(Set.of(ALPHA, BETA)));
        entity.setStart(BASE);
        entity.setPeriod("P2M14D");
        entity.setPublished(true);
        entity.setSuccessCriteria("Synthetic success.");
        entity.setGoodSuccessCriteria("Synthetic good success.");
        entity.setOutstandingSuccessCriteria("Synthetic outstanding success.");
        return entity;
    }
}
