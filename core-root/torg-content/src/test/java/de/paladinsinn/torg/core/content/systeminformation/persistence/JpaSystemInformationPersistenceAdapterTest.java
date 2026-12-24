/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.persistence;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaSystemInformationPersistenceAdapterTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");

    @Mock
    private SystemInformationEntityRepository repository;
    private JpaSystemInformationPersistenceAdapter adapter;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        adapter = new JpaSystemInformationPersistenceAdapter(repository, new SystemInformationEntityMapperImpl());
    }

    private SystemInformation message() {
        return SystemInformation.builder().id(id).texts(Map.of("en", "Maintenance")).start(NOW).end(NOW.plusDays(1))
                .status(SystemInformationStatus.CURRENT).created(NOW).modified(NOW).build();
    }

    private SystemInformationEntity entity(final long version) {
        var entity = new SystemInformationEntity();
        entity.setId(id);
        entity.setTexts(new java.util.LinkedHashMap<>(Map.of("en", "Maintenance")));
        entity.setStatus(SystemInformationStatus.ARCHIVED);
        entity.setCreated(NOW);
        entity.setModified(NOW);
        entity.setArchived(NOW);
        entity.setVersion(version);
        return entity;
    }

    @Test
    void savesAndFlushesThroughTheMapper() {
        var versionBeforeSave = new java.util.concurrent.atomic.AtomicReference<Long>(-1L);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> {
            SystemInformationEntity entity = invocation.getArgument(0);
            versionBeforeSave.set(entity.getVersion());
            entity.setVersion(0L);
            return entity;
        });

        var saved = adapter.save(message());

        var captor = ArgumentCaptor.forClass(SystemInformationEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getTexts()).containsEntry("en", "Maintenance");
        assertThat(captor.getValue().getStart()).isEqualTo(NOW);
        assertThat(versionBeforeSave.get()).isNull();
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getEnd()).isEqualTo(NOW.plusDays(1));
    }

    @Test
    void translatesAStaleVersionAndASecondCurrentMessageIntoAConflict() {
        when(repository.saveAndFlush(any())).thenThrow(new OptimisticLockingFailureException("stale"))
                .thenThrow(new DataIntegrityViolationException("unique"));
        assertThatThrownBy(() -> adapter.save(message())).isInstanceOf(SystemInformationConflictException.class)
                .hasMessageContaining(id.toString());

        assertThatThrownBy(() -> adapter.save(message())).isInstanceOf(SystemInformationConflictException.class)
                .hasMessageContaining("current");
    }

    @Test
    void readsByIdAndTheCurrentMessage() {
        when(repository.findById(id)).thenReturn(Optional.of(entity(4)));
        when(repository.findFirstByStatus(SystemInformationStatus.CURRENT)).thenReturn(Optional.empty());

        assertThat(adapter.findById(id)).map(SystemInformation::getVersion).contains(4L);
        assertThat(adapter.findCurrent()).isEmpty();
    }

    @Test
    void readsTheArchiveNewestFirst() {
        when(repository.findByStatus(eq(SystemInformationStatus.ARCHIVED), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(entity(1)), invocation.getArgument(1), 21));

        var page = adapter.findArchived(2, 10);

        var captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByStatus(eq(SystemInformationStatus.ARCHIVED), captor.capture());
        assertThat(captor.getValue()).isEqualTo(PageRequest.of(2, 10,
                Sort.by(Sort.Order.desc("archived"), Sort.Order.desc("created"))));
        assertThat(page.content()).extracting(SystemInformation::getId).containsExactly(id);
        assertThat(page.totalElements()).isEqualTo(21);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.page()).isEqualTo(2);
    }
}
