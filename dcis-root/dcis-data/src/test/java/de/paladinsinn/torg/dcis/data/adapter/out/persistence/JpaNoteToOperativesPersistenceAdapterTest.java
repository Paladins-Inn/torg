/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Period;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BETA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JpaNoteToOperativesPersistenceAdapterTest {
    private NoteToOperativesRepository repository;
    private HistoryPersistencePort history;
    private JpaNoteToOperativesPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(NoteToOperativesRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaNoteToOperativesPersistenceAdapter(repository, new NoteToOperativesEntityMapperImpl());
    }

    @Test
    void requiresAllCollaborators() {
        NoteToOperativesEntityMapperImpl mapper = new NoteToOperativesEntityMapperImpl();

        assertThatNullPointerException()
                .isThrownBy(() -> new JpaNoteToOperativesPersistenceAdapter(null, mapper));
        assertThatNullPointerException()
                .isThrownBy(() -> new JpaNoteToOperativesPersistenceAdapter(repository, null));
    }

    @Test
    void findsNotesById() {
        de.paladinsinn.torg.dcis.data.model.NoteToOperatives stored = entity(UUID.randomUUID());
        when(repository.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThat(adapter.findById(stored.getId())).hasValueSatisfying(note -> {
            assertThat(note.getName()).isEqualTo("Syn Note");
            assertThat(note.getInternalNote()).isEqualTo("Synthetic internal note.");
            assertThat(note.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
            assertThat(note.getPeriod()).isEqualTo(Period.ofWeeks(2));
            assertThat(note.getVersion()).isEqualTo(3);
        });
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTheLatestPublishDateFirstThenByNameAndId() {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 3,
                Sort.by(Sort.Order.desc("ced").nullsLast(), Sort.Order.desc("publishDate")).and(Sort.by("name")).and(Sort.by("id")));
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID())), pageable, 1));

        Page<NoteToOperatives> page = adapter.search(ALPHA, NoteToOperativesFilter.all(), BASE, new PageRequest(0, 3));

        assertThat(page.content()).extracting(NoteToOperatives::getName).containsExactly("Syn Note");
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void savesANewNoteWithoutWritingHistory() {
        NoteToOperatives note = note("Syn Note", BASE, ALPHA);
        when(repository.findById(note.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), ORGA, "Created");

        NoteToOperatives saved = adapter.save(note);

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.NoteToOperatives> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.NoteToOperatives.class);
        verify(repository).saveAndFlush(stored.capture());
        // The history recorder writes the entry from the domain event of the use case (ADR-053).
        verifyNoInteractions(history);
        assertThat(stored.getValue().getPeriod()).isEqualTo("P1M");
        assertThat(stored.getValue().getFactions()).containsExactly(ALPHA);
        assertThat(saved.getId()).isEqualTo(note.getId());
    }

    @Test
    void updatesTheStoredNoteAndKeepsItsVersionAndCreationTime() {
        UUID id = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.NoteToOperatives stored = entity(id);
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(stored)).thenReturn(stored);
        NoteToOperatives changed = note("Syn Renamed", BASE.plusDays(2), BETA).toBuilder()
                .id(id).version(0).created(BASE.plusDays(5)).build();

        adapter.save(changed);

        assertThat(stored.getVersion()).isEqualTo(3);
        assertThat(stored.getCreated()).isEqualTo(BASE);
        assertThat(stored.getName()).isEqualTo("Syn Renamed");
        assertThat(stored.getFactions()).containsExactly(BETA);
        assertThat(stored.getPeriod()).isEqualTo("P1M");
        assertThat(stored.getInternalNote()).isNull();
    }

    @Test
    void savesANoteWithoutIdAsNewOne() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        adapter.save(note("Syn Note", BASE, ALPHA).toBuilder().id(null).build());

        verify(repository, never()).findById(any());
    }

    private static de.paladinsinn.torg.dcis.data.model.NoteToOperatives entity(final UUID id) {
        de.paladinsinn.torg.dcis.data.model.NoteToOperatives entity =
                new de.paladinsinn.torg.dcis.data.model.NoteToOperatives();
        entity.setId(id);
        entity.setVersion(3);
        entity.setCreated(BASE);
        entity.setName("Syn Note");
        entity.setFactions(new LinkedHashSet<>(List.of(ALPHA, BETA)));
        entity.setDescription("Synthetic description.");
        entity.setInternalNote("Synthetic internal note.");
        entity.setPublishDate(BASE);
        entity.setStart(BASE);
        entity.setPeriod("P14D");
        return entity;
    }
    @Test
    void findsEntriesByIdsForTheImagesOfTheTiles() {
        de.paladinsinn.torg.dcis.data.model.NoteToOperatives stored = entity(UUID.randomUUID());
        when(repository.findAllById(List.of(stored.getId()))).thenReturn(List.of(stored));

        assertThat(adapter.findByIds(List.of(stored.getId())))
                .extracting(de.paladinsinn.torg.dcis.domain.model.NoteToOperatives::getId).containsExactly(stored.getId());
    }

}
