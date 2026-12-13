/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.domain.model.CosmReference;
import de.paladinsinn.torg.codex.domain.model.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaOperativePersistenceAdapterTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 12, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final CosmReference AYSLE =
            new CosmReference(UUID.fromString("6cf031c3-ab0a-4d12-9173-91d74f7c809f"), "Aysle");

    private OperativeRepository repository;
    private JpaOperativePersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(OperativeRepository.class);
        adapter = new JpaOperativePersistenceAdapter(repository, new OperativeEntityMapperImpl());
    }

    @Test
    void requiresRepositoryAndMapper() {
        OperativeEntityMapperImpl mapper = new OperativeEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaOperativePersistenceAdapter(null, mapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaOperativePersistenceAdapter(repository, null));
    }

    @Test
    void mapsEntitiesFoundById() {
        de.paladinsinn.torg.dcis.data.model.Operative entity = entity(UUID.randomUUID());
        when(repository.findById(entity.getId())).thenReturn(Optional.of(entity));

        Operative operative = adapter.findById(entity.getId()).orElseThrow();

        assertThat(operative.getId()).isEqualTo(entity.getId());
        assertThat(operative.getCosm()).isEqualTo(AYSLE);
        assertThat(operative.getHistory()).singleElement()
                .extracting(OperativeHistoryEntry::getSuccess).isEqualTo(SuccessState.GOOD);
    }

    @Test
    void listsOperativesOfANamespace() {
        when(repository.findByNameSpace("klenkes74")).thenReturn(List.of(entity(UUID.randomUUID())));

        assertThat(adapter.findByNameSpace("klenkes74")).hasSize(1);
    }

    @Test
    void pagesOperativesOfANamespace() {
        when(repository.findByNameSpace("klenkes74", Pageable.ofSize(2).withPage(1)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), Pageable.ofSize(2).withPage(1), 3));

        Page<Operative> page = adapter.findByNameSpace("klenkes74", new PageRequest(1, 2));

        assertThat(page.content()).hasSize(1);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    void pagesAllOperatives() {
        when(repository.findAll(Pageable.ofSize(50).withPage(0)))
                .thenReturn(new PageImpl<>(List.of(), Pageable.ofSize(50), 0));

        assertThat(adapter.findAll(new PageRequest(0, 50)).content()).isEmpty();
    }

    @Test
    void createsNewEntitiesForUnknownOperatives() {
        Operative operative = domain(UUID.randomUUID());
        when(repository.findById(operative.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = adapter.save(operative);

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Operative> captor =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Operative.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getVersion()).isNull();
        assertThat(captor.getValue().getCosmId()).isEqualTo(AYSLE.id());
        assertThat(captor.getValue().getCosmName()).isEqualTo("Aysle");
        assertThat(saved.getName()).isEqualTo("Quin-Sebastian");
    }

    @Test
    void createsNewEntitiesForOperativesWithoutId() {
        Operative operative = domain(null);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        adapter.save(operative);

        verify(repository, never()).findById(any());
    }

    @Test
    void updatesExistingEntitiesKeepingIdVersionAndCreation() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Operative existing = entity(id);
        existing.setVersion(3);
        existing.setCreated(NOW.minusYears(1));
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        Operative saved = adapter.save(domain(id).toBuilder().name("Renamed").created(NOW).xp(77).build());

        assertThat(existing.getVersion()).isEqualTo(3);
        assertThat(existing.getCreated()).isEqualTo(NOW.minusYears(1));
        assertThat(existing.getName()).isEqualTo("Renamed");
        assertThat(saved.getXp()).isEqualTo(77);
        assertThat(saved.getHistory()).isEmpty();
    }

    @Test
    void deletesById() {
        UUID id = UUID.randomUUID();

        adapter.deleteById(id);

        verify(repository).deleteById(id);
    }

    private static Operative domain(final UUID id) {
        return Operative.builder()
                .id(id)
                .nameSpace("klenkes74")
                .name("Quin-Sebastian")
                .cosm(AYSLE)
                .xp(120)
                .money(400)
                .created(NOW)
                .build();
    }

    private static de.paladinsinn.torg.dcis.data.model.Operative entity(final UUID id) {
        de.paladinsinn.torg.dcis.data.model.OperativeHistoryEntry entry =
                new de.paladinsinn.torg.dcis.data.model.OperativeHistoryEntry();
        entry.setMissionUid(UUID.randomUUID());
        entry.setMissionName("Relics of Power");
        entry.setMissionDate(NOW);
        entry.setXp(5);
        entry.setPayment(200);
        entry.setSuccess(SuccessState.GOOD);

        de.paladinsinn.torg.dcis.data.model.Operative entity = new de.paladinsinn.torg.dcis.data.model.Operative();
        entity.setId(id);
        entity.setNameSpace("klenkes74");
        entity.setName("Quin-Sebastian");
        entity.setCosmId(AYSLE.id());
        entity.setCosmName(AYSLE.name());
        entity.setCreated(NOW);
        entity.setHistory(new java.util.ArrayList<>(List.of(entry)));
        return entity;
    }
}
