/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JpaHistoryPersistenceAdapterTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 21, 10, 0, 0, 0, ZoneOffset.UTC);

    private static final UUID CREATOR = UUID.fromString("90000000-0000-4000-8000-000000000001");

    private HistoryEntryRepository repository;
    private JpaHistoryPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(HistoryEntryRepository.class);
        adapter = new JpaHistoryPersistenceAdapter(repository, new HistoryEntryEntityMapperImpl());
    }

    private static HistoryEntry entry() {
        return HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(UUID.randomUUID())
                .creator(CREATOR).type(HistoryType.PRIVATE).data("Synthetic note").created(NOW).build();
    }

    @Test
    void requiresRepositoryAndMapper() {
        HistoryEntryEntityMapperImpl mapper = new HistoryEntryEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaHistoryPersistenceAdapter(null, mapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaHistoryPersistenceAdapter(repository, null));
    }

    @Test
    void appendsEntriesWithModifiedEqualToCreated() {
        HistoryEntry entry = entry();
        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.HistoryEntry> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.HistoryEntry.class);
        when(repository.saveAndFlush(stored.capture())).thenAnswer(invocation -> invocation.getArgument(0));

        HistoryEntry appended = adapter.append(entry);

        assertThat(stored.getValue().getModified()).isEqualTo(NOW);
        assertThat(stored.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(stored.getValue().getDeleted()).isNull();
        assertThat(appended).isEqualTo(entry);
        assertThat(appended.getData()).isEqualTo("Synthetic note");
        assertThat(appended.getType()).isEqualTo(HistoryType.PRIVATE);
    }

    @Test
    void pseudonymizesTheEntriesOfTheFormerOwner() {
        UUID owner = UUID.randomUUID();
        when(repository.pseudonymize(HistoryOwnerType.OPERATIVE, owner, CREATOR,
                HistoryEntry.PSEUDONYMIZED_DATA, NOW)).thenReturn(3);

        assertThat(adapter.pseudonymize(new HistoryPseudonymization(HistoryOwnerType.OPERATIVE, owner, CREATOR,
                HistoryEntry.PSEUDONYMIZED_DATA, NOW))).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pagesEntriesNewestFirst() {
        de.paladinsinn.torg.dcis.data.model.HistoryEntry stored =
                new HistoryEntryEntityMapperImpl().toEntity(entry());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findAll(any(Specification.class), pageable.capture()))
                .thenReturn(new PageImpl<>(List.of(stored)));

        Page<HistoryEntry> page = adapter.find(HistoryOwnerType.OPERATIVE, stored.getOwnerId(),
                Set.of(HistoryType.PUBLIC), CREATOR, false, new PageRequest(1, 5));

        assertThat(page.content()).extracting(HistoryEntry::getId).containsExactly(stored.getId());
        assertThat(page.page()).isEqualTo(1);
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getSort().getOrderFor("created"))
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.DESC);
    }
}
