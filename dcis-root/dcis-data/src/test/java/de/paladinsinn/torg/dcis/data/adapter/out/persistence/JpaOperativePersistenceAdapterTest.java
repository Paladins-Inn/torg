/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.domain.model.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaOperativePersistenceAdapterTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 12, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final String AYSLE = "aysle";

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
        assertThat(operative.getFaction()).isEqualTo("delphi-council");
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
    @SuppressWarnings("unchecked")
    void searchesWithinAFactionSortedByName() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(
                1, 2, org.springframework.data.domain.Sort.by("name").and(org.springframework.data.domain.Sort.by("id")));
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), pageable, 3));

        Page<Operative> page = adapter.search("delphi-council", OperativeFilter.all(), new PageRequest(1, 2));

        assertThat(page.content()).hasSize(1);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalElements()).isEqualTo(3);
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
        assertThat(captor.getValue().getCosmSlug()).isEqualTo(AYSLE);
        assertThat(captor.getValue().getFactionSlug()).isEqualTo("other-faction");
        assertThat(captor.getValue().getOccupation()).isEqualTo("Pilot");
        assertThat(captor.getValue().getPortraitUrl()).isEqualTo("https://example.org/a.png");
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
                .faction("other-faction")
                .occupation("Pilot")
                .portraitUrl("https://example.org/a.png")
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
        entity.setCosmSlug(AYSLE);
        entity.setFactionSlug("delphi-council");
        entity.setCreated(NOW);
        entity.setHistory(new java.util.ArrayList<>(List.of(entry)));
        return entity;
    }
}
