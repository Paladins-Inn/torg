/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaOperativePersistenceAdapterTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 12, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final String AYSLE = "aysle";
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID FORMER_OWNER = UUID.fromString("90000000-0000-4000-8000-000000000002");

    private OperativeRepository repository;
    private HistoryPersistencePort history;
    private JpaOperativePersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(OperativeRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaOperativePersistenceAdapter(repository, new OperativeEntityMapperImpl(), history);
    }

    @Test
    void requiresRepositoryAndMapper() {
        OperativeEntityMapperImpl mapper = new OperativeEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaOperativePersistenceAdapter(null, mapper, history));
        assertThatNullPointerException().isThrownBy(() -> new JpaOperativePersistenceAdapter(repository, null, history));
        assertThatNullPointerException().isThrownBy(() -> new JpaOperativePersistenceAdapter(repository, mapper, null));
    }

    @Test
    void pseudonymizesTheHistoryTogetherWithTheOperative() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(id)
                .creator(null).data("Deleted operative").created(NOW).build();
        HistoryPseudonymization rewrite = new HistoryPseudonymization(HistoryOwnerType.OPERATIVE, id, FORMER_OWNER,
                HistoryEntry.PSEUDONYMIZED_DATA, NOW);

        Operative saved = adapter.pseudonymize(domain(id), entry, rewrite);

        assertThat(saved.getId()).isEqualTo(id);
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(history);
        order.verify(history).pseudonymize(rewrite);
        order.verify(history).append(entry);
    }

    @Test
    void savesTheOperativeAndAppendsTheEntryOfTheChange() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(id)
                .creator(OWNER).data("Created operative").created(NOW).build();

        Operative saved = adapter.save(domain(id), entry);

        assertThat(saved.getId()).isEqualTo(id);
        verify(history).append(entry);
    }

    @Test
    void mapsEntitiesFoundById() {
        de.paladinsinn.torg.dcis.data.model.Operative entity = entity(UUID.randomUUID());
        when(repository.findById(entity.getId())).thenReturn(Optional.of(entity));

        Operative operative = adapter.findById(entity.getId()).orElseThrow();

        assertThat(operative.getId()).isEqualTo(entity.getId());
        assertThat(operative.getCosm()).isEqualTo(AYSLE);
        assertThat(operative.getFaction()).isEqualTo("delphi-council");
        assertThat(operative.getOwner()).isEqualTo(OWNER);
        assertThat(operative.getName()).isEqualTo("Quin-Sebastian");
    }

    @Test
    void listsOperativesOfAnOwner() {
        when(repository.findByOwner(OWNER)).thenReturn(List.of(entity(UUID.randomUUID())));

        assertThat(adapter.findByOwner(OWNER)).hasSize(1);
    }

    @Test
    void pagesOperativesOfAnOwner() {
        when(repository.findByOwner(OWNER, Pageable.ofSize(2).withPage(1)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), Pageable.ofSize(2).withPage(1), 3));

        Page<Operative> page = adapter.findByOwner(OWNER, new PageRequest(1, 2));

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
        assertThat(saved.getMoney()).isEqualTo(400);
    }

    @Test
    void findsOperativesByTheirIds() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(repository.findAllById(List.of(first, second))).thenReturn(List.of(entity(first), entity(second)));

        assertThat(adapter.findByIds(List.of(first, second)))
                .extracting(Operative::getId).containsExactly(first, second);
        assertThat(adapter.findByIds(List.of())).isEmpty();
    }

    @Test
    void mapsTheTextsAndTheAccountOfTheOperativeBothWays() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Operative entity = entity(id);
        entity.setXp(5);
        entity.setMoney(200);
        entity.setDescription("Synthetic description");
        entity.setNotes("Synthetic notes");
        when(repository.findById(id)).thenReturn(Optional.of(entity));

        Operative operative = adapter.findById(id).orElseThrow();

        assertThat(operative.getXp()).isEqualTo(5);
        assertThat(operative.getMoney()).isEqualTo(200);
        assertThat(operative.getDescription()).isEqualTo("Synthetic description");
        assertThat(operative.getNotes()).isEqualTo("Synthetic notes");

        UUID fresh = UUID.randomUUID();
        when(repository.findById(fresh)).thenReturn(Optional.empty());
        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Operative> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Operative.class);
        when(repository.saveAndFlush(stored.capture())).thenAnswer(invocation -> invocation.getArgument(0));

        adapter.save(domain(fresh).toBuilder().description("Synthetic description").notes("Synthetic notes").build());

        assertThat(stored.getValue().getXp()).isEqualTo(120);
        assertThat(stored.getValue().getMoney()).isEqualTo(400);
        assertThat(stored.getValue().getDescription()).isEqualTo("Synthetic description");
        assertThat(stored.getValue().getNotes()).isEqualTo("Synthetic notes");
    }

    @Test
    void asksTheRepositoryWhetherTheOwnerHasAnotherOperativeWithTheName() {
        UUID self = UUID.randomUUID();
        when(repository.existsByOwnerAndNameAndIdNot(OWNER, "Quin-Sebastian", self)).thenReturn(true);
        when(repository.existsByOwnerAndName(OWNER, "Quin-Sebastian")).thenReturn(false);

        assertThat(adapter.existsByOwnerAndName(OWNER, "Quin-Sebastian", self)).isTrue();
        assertThat(adapter.existsByOwnerAndName(OWNER, "Quin-Sebastian", null)).isFalse();
    }

    @Test
    void aViolationOfTheNameConstraintIsReportedAsTheRuleViolationOfTheName() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key",
                new ConstraintViolationException("duplicate key", new SQLException("duplicate"),
                        "dcis_operative_owner_name_uk")));

        assertThatThrownBy(() -> adapter.save(domain(id)))
                .isInstanceOfSatisfying(InvalidOperativeException.class, exception ->
                        assertThat(exception.violationCodes())
                                .containsExactly(Violation.of("name", Violation.NAME_TAKEN)));
        verify(history, never()).append(any());
    }

    @Test
    void otherIntegrityViolationsAreNotTranslated() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        DataIntegrityViolationException other = new DataIntegrityViolationException("other",
                new ConstraintViolationException("other", new SQLException("other"), "dcis_operative_faction_fk"));
        DataIntegrityViolationException unknown = new DataIntegrityViolationException("unknown");
        when(repository.saveAndFlush(any())).thenThrow(other).thenThrow(unknown);

        assertThatThrownBy(() -> adapter.save(domain(id))).isSameAs(other);
        assertThatThrownBy(() -> adapter.save(domain(id))).isSameAs(unknown);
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
                .owner(OWNER)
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
        de.paladinsinn.torg.dcis.data.model.Operative entity = new de.paladinsinn.torg.dcis.data.model.Operative();
        entity.setId(id);
        entity.setOwner(OWNER);
        entity.setName("Quin-Sebastian");
        entity.setCosmSlug(AYSLE);
        entity.setFactionSlug("delphi-council");
        entity.setCreated(NOW);
        return entity;
    }

    @Test
    void pagesTheOperativesOfAnOwnerInAFactionSortedByName() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(
                1, 2, org.springframework.data.domain.Sort.by("name").and(org.springframework.data.domain.Sort.by("id")));
        when(repository.findByFactionSlugAndOwnerAndDeletedIsNull("delphi-council", OWNER, pageable))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), pageable, 3));

        Page<Operative> page = adapter.findByOwner("delphi-council", OWNER, new PageRequest(1, 2));

        assertThat(page.content()).hasSize(1);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalElements()).isEqualTo(3);
    }
}
