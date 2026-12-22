/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.data.model.Mission;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampaignPersistenceSupportTest {
    private MissionRepository repository;

    @BeforeEach
    void setUp() {
        repository = mock(MissionRepository.class);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void turnsThePageOfThePortIntoASortedPageOfSpringData() {
        Sort sort = Sort.by("name");

        Pageable pageable = CampaignPersistenceSupport.pageable(new PageRequest(3, 7), sort);

        assertThat(pageable.getPageNumber()).isEqualTo(3);
        assertThat(pageable.getPageSize()).isEqualTo(7);
        assertThat(pageable.getSort()).isEqualTo(sort);
    }

    @Test
    void mapsThePageOfSpringDataKeepingTheRequestAndTheTotal() {
        PageRequest request = new PageRequest(1, 2);
        org.springframework.data.domain.Page<String> found =
                new PageImpl<>(List.of("syn-a", "syn-b"), org.springframework.data.domain.PageRequest.of(1, 2), 5);

        Page<Integer> page = CampaignPersistenceSupport.page(found, request, String::length);

        assertThat(page.content()).containsExactly(5, 5);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(5);
    }

    @Test
    void updatesTheStoredEntity() {
        UUID id = UUID.randomUUID();
        Mission stored = new Mission();
        stored.setId(id);
        when(repository.findById(id)).thenReturn(Optional.of(stored));

        Mission result = CampaignPersistenceSupport.store(id, repository, Mission::new,
                entity -> entity.setName("Syn Updated"));

        assertThat(result).isSameAs(stored);
        assertThat(result.getName()).isEqualTo("Syn Updated");
        verify(repository).saveAndFlush(stored);
    }

    @Test
    void createsANewEntityForAnUnknownId() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        Mission created = new Mission();

        Mission result = CampaignPersistenceSupport.store(id, repository, () -> created,
                entity -> entity.setName("never applied"));

        assertThat(result).isSameAs(created);
        assertThat(result.getName()).isNull();
    }

    @Test
    void createsANewEntityWithoutLookingUpAMissingId() {
        Mission created = new Mission();

        Mission result = CampaignPersistenceSupport.store(null, repository, () -> created,
                entity -> entity.setName("never applied"));

        assertThat(result).isSameAs(created);
        verify(repository, never()).findById(any());
    }
}
