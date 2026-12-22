/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.operativeDebrief;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaDebriefPersistenceAdapterTest {
    private DebriefRepository repository;
    private HistoryPersistencePort history;
    private JpaDebriefPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(DebriefRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaDebriefPersistenceAdapter(repository, new DebriefEntityMapperImpl(), history);
    }

    @Test
    void requiresAllCollaborators() {
        DebriefEntityMapperImpl mapper = new DebriefEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaDebriefPersistenceAdapter(null, mapper, history));
        assertThatNullPointerException().isThrownBy(() -> new JpaDebriefPersistenceAdapter(repository, null, history));
        assertThatNullPointerException().isThrownBy(() -> new JpaDebriefPersistenceAdapter(repository, mapper, null));
    }

    @Test
    void findsDebriefsByIdAndByTheirBriefings() {
        UUID operative = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Debrief stored = entity(UUID.randomUUID(), operative);
        when(repository.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(repository.findByBriefing(stored.getBriefing())).thenReturn(Optional.of(stored));
        when(repository.findByBriefingIn(List.of(stored.getBriefing()))).thenReturn(List.of(stored));

        assertThat(adapter.findById(stored.getId())).hasValueSatisfying(debrief -> {
            assertThat(debrief.getSuccess()).isEqualTo(DebriefSuccess.SUCCESS);
            assertThat(debrief.getVersion()).isEqualTo(1);
            assertThat(debrief.getTeam()).extracting(OperativeDebrief::getOperative, OperativeDebrief::getSuccess)
                    .containsExactly(tuple(operative, DebriefSuccess.GOOD));
        });
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
        assertThat(adapter.findByBriefing(stored.getBriefing())).map(Debrief::getId).contains(stored.getId());
        assertThat(adapter.findByBriefing(UUID.randomUUID())).isEmpty();
        assertThat(adapter.findByBriefings(List.of(stored.getBriefing()))).extracting(Debrief::getId)
                .containsExactly(stored.getId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTheNewestFirst() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(1, 1,
                Sort.by(Sort.Direction.DESC, "created").and(Sort.by("id")));
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID(), UUID.randomUUID())), pageable, 2));

        Page<Debrief> page = adapter.search(ALPHA, DebriefFilter.all(), COMMANDER, new PageRequest(1, 1));

        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(2);
    }

    @Test
    void savesANewDebriefAndAppendsTheEntryOfTheChangeAfterIt() {
        UUID operative = UUID.randomUUID();
        Debrief debrief = debrief(UUID.randomUUID(), BASE, operativeDebrief(operative));
        when(repository.findById(debrief.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(HistoryOwnerType.DEBRIEF, debrief.getId(), COMMANDER, "Created");

        Debrief saved = adapter.save(debrief, entry);

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Debrief> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Debrief.class);
        InOrder order = inOrder(repository, history);
        order.verify(repository).saveAndFlush(stored.capture());
        order.verify(history).append(entry);
        assertThat(stored.getValue().getTeam())
                .extracting(de.paladinsinn.torg.dcis.data.model.OperativeDebrief::getOperative,
                        de.paladinsinn.torg.dcis.data.model.OperativeDebrief::getDescription)
                .containsExactly(tuple(operative, "Synthetic debrief of the operative."));
        assertThat(saved.getBriefing()).isEqualTo(debrief.getBriefing());
    }

    @Test
    void updatesTheStoredDebriefAndKeepsItsVersionAndCreationTime() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Debrief stored = entity(id, UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(stored)).thenReturn(stored);
        Debrief changed = debrief(stored.getBriefing(), BASE.plusDays(4)).toBuilder()
                .id(id).version(0).success(DebriefSuccess.OUTSTANDING).build();

        adapter.save(changed, entry(HistoryOwnerType.DEBRIEF, id, COMMANDER, "Modified"));

        assertThat(stored.getVersion()).isEqualTo(1);
        assertThat(stored.getCreated()).isEqualTo(BASE);
        assertThat(stored.getSuccess()).isEqualTo(DebriefSuccess.OUTSTANDING);
        assertThat(stored.getTeam()).isEmpty();
    }

    @Test
    void savesADebriefWithoutIdAsNewOne() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        adapter.save(debrief(UUID.randomUUID(), BASE).toBuilder().id(null).build(),
                entry(HistoryOwnerType.DEBRIEF, UUID.randomUUID(), COMMANDER, "Created"));

        verify(repository, never()).findById(any());
    }

    private static de.paladinsinn.torg.dcis.data.model.Debrief entity(final UUID id, final UUID operative) {
        de.paladinsinn.torg.dcis.data.model.OperativeDebrief member =
                new de.paladinsinn.torg.dcis.data.model.OperativeDebrief();
        member.setOperative(operative);
        member.setDescription("Synthetic debrief of the operative.");
        member.setSuccess(DebriefSuccess.GOOD);
        de.paladinsinn.torg.dcis.data.model.Debrief entity = new de.paladinsinn.torg.dcis.data.model.Debrief();
        entity.setId(id);
        entity.setVersion(1);
        entity.setCreated(BASE);
        entity.setBriefing(UUID.randomUUID());
        entity.setSuccess(DebriefSuccess.SUCCESS);
        entity.setDescription("Synthetic debrief.");
        entity.setTeam(new LinkedHashSet<>(List.of(member)));
        return entity;
    }
}
