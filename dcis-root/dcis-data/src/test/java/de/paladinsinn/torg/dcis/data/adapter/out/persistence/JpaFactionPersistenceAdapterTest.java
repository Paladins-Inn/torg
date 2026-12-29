/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JpaFactionPersistenceAdapterTest {
    private static final UUID TH = UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 21, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Sort BY_SLUG = Sort.by("slug");

    private FactionRepository repository;
    private OperativeRepository operatives;
    private HistoryPersistencePort history;
    private JpaFactionPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(FactionRepository.class);
        operatives = mock(OperativeRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaFactionPersistenceAdapter(repository, new FactionEntityMapperImpl(), operatives);
    }

    /** The Torg Codex publishes the cosm of a faction later (ADR-043). */
    @Test
    void onlyTheCosmUnknownIsReplaced() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Faction stored = entity(id, "syn-faction");
        stored.setCosm("unknown");
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction saved = adapter.save(domain(id, "syn-faction").toBuilder().codexRevision(4L).withdrawn(NOW).build());

        assertThat(saved.getCosm()).isEqualTo("tharkold");
        assertThat(saved.getCosmId()).isEqualTo(TH);
        assertThat(saved.getCodexRevision()).isEqualTo(4);
        assertThat(saved.getWithdrawn()).isEqualTo(NOW);
    }

    @Test
    void requiresAllCollaborators() {
        FactionEntityMapperImpl mapper = new FactionEntityMapperImpl();

        assertThatNullPointerException()
                .isThrownBy(() -> new JpaFactionPersistenceAdapter(null, mapper, operatives));
        assertThatNullPointerException()
                .isThrownBy(() -> new JpaFactionPersistenceAdapter(repository, null, operatives));
        assertThatNullPointerException()
                .isThrownBy(() -> new JpaFactionPersistenceAdapter(repository, mapper, null));
    }

    @Test
    void savesANewFactionWithoutWritingHistory() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(id, "Created faction");

        Faction saved = adapter.save(domain(id, "syn-faction"));

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Faction> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Faction.class);
        verify(repository).saveAndFlush(stored.capture());
        // The history recorder writes the entry from the domain event of the use case (ADR-053).
        verifyNoInteractions(history);
        assertThat(stored.getValue().getId()).isEqualTo(id);
        assertThat(stored.getValue().getSlug()).isEqualTo("syn-faction");
        assertThat(stored.getValue().getDescription()).isEqualTo("Synthetic faction.");
        assertThat(saved.getId()).isEqualTo(id);
        assertThat(saved.getName()).isEqualTo("SYN Faction");
    }

    @Test
    void updatesTheStoredFactionAndKeepsItsVersionAndCreationTime() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Faction stored = entity(id, "syn-faction");
        stored.setVersion(3);
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Faction changed = domain(id, "syn-faction").toBuilder()
                .name("SYN Renamed").systemName("New System").cosm("aysle").cosmId(java.util.UUID.randomUUID()).created(NOW.plusDays(5))
                .deleted(NOW.plusDays(1)).build();

        Faction saved = adapter.save(changed);

        verify(repository).saveAndFlush(stored);
        assertThat(stored.getVersion()).isEqualTo(3);
        assertThat(stored.getCreated()).isEqualTo(NOW);
        assertThat(stored.getName()).isEqualTo("SYN Renamed");
        assertThat(stored.getSystemName()).isEqualTo("New System");
        assertThat(stored.getCosm()).as("the cosm never changes").isEqualTo("tharkold");
        assertThat(stored.getCosmId()).as("neither does its ID").isEqualTo(TH);
        assertThat(stored.getDeleted()).isEqualTo(NOW.plusDays(1));
        assertThat(saved.isDeleted()).isTrue();
    }

    @Test
    void savesAFactionWithoutIdAsNewOne() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Faction saved = adapter.save(domain(null, "syn-faction"));

        assertThat(saved.getSlug()).isEqualTo("syn-faction");
        verify(repository, org.mockito.Mockito.never()).findById(any());
    }

    @Test
    void findsFactionsByIdAndBySlugIncludingDeletedOnes() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Faction deleted = entity(id, "syn-deleted");
        deleted.setDeleted(NOW);
        when(repository.findById(id)).thenReturn(Optional.of(deleted));
        when(repository.findBySlug("syn-deleted")).thenReturn(Optional.of(deleted));

        assertThat(adapter.findById(id)).hasValueSatisfying(faction -> {
            assertThat(faction.getSlug()).isEqualTo("syn-deleted");
            assertThat(faction.isDeleted()).isTrue();
        });
        assertThat(adapter.findBySlug("syn-deleted")).hasValueSatisfying(faction ->
                assertThat(faction.getId()).isEqualTo(id));
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
        assertThat(adapter.findBySlug("syn-missing")).isEmpty();
    }

    @Test
    void listsTheActiveFactionsOrderedBySlug() {
        when(repository.findByDeletedIsNull(BY_SLUG))
                .thenReturn(List.of(entity(UUID.randomUUID(), "syn-a"), entity(UUID.randomUUID(), "syn-b")));

        assertThat(adapter.findAllActive()).extracting(Faction::getSlug).containsExactly("syn-a", "syn-b");
    }

    @Test
    void pagesTheActiveFactionsOrderedBySlug() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(1, 2, BY_SLUG);
        when(repository.findByDeletedIsNull(pageable))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID(), "syn-c")), pageable, 3));

        Page<Faction> page = adapter.findAllActive(new PageRequest(1, 2));

        assertThat(page.content()).extracting(Faction::getSlug).containsExactly("syn-c");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    void aSlugExistsAlsoWhenItsFactionIsDeleted() {
        when(repository.existsBySlug("syn-deleted")).thenReturn(true);

        assertThat(adapter.slugExists("syn-deleted")).isTrue();
        assertThat(adapter.slugExists("syn-free")).isFalse();
    }

    @Test
    void countsTheActiveOperativesOfTheFaction() {
        when(operatives.countByFactionSlugAndDeletedIsNull("syn-faction")).thenReturn(4L);

        assertThat(adapter.countActiveOperatives("syn-faction")).isEqualTo(4L);
        assertThat(adapter.countActiveOperatives("syn-empty")).isZero();
    }

    private static Faction domain(final UUID id, final String slug) {
        return Faction.builder()
                .id(id).slug(slug).name("SYN Faction").description("Synthetic faction.")
                .cosm("tharkold").cosmId(TH).systemName("SYN System")
                .created(NOW).modified(NOW)
                .build();
    }

    private static de.paladinsinn.torg.dcis.data.model.Faction entity(final UUID id, final String slug) {
        de.paladinsinn.torg.dcis.data.model.Faction entity = new de.paladinsinn.torg.dcis.data.model.Faction();
        entity.setId(id);
        entity.setVersion(0);
        entity.setCreated(NOW);
        entity.setModified(NOW);
        entity.setSlug(slug);
        entity.setName("SYN Faction");
        entity.setDescription("Synthetic faction.");
        entity.setCosm("tharkold");
        entity.setCosmId(TH);
        entity.setSystemName("SYN System");
        return entity;
    }

    private static HistoryEntry entry(final UUID id, final String data) {
        return HistoryEntry.builder().ownerType(HistoryOwnerType.FACTION).ownerId(id)
                .creator(ORGA).data(data).created(NOW).build();
    }
}
