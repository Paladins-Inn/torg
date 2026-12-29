/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.data.mapper.CampaignEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.CampaignRepository;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A change that another transaction commits while the campaign is saved (ADR-062). */
class JpaCampaignPersistenceAdapterTest {
    @Test
    void aParallelChangeIsAConflict() {
        UUID id = new UUID(1, 1);
        CampaignRepository repository = mock(CampaignRepository.class);
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new ObjectOptimisticLockingFailureException("campaign", id));
        JpaCampaignPersistenceAdapter adapter = new JpaCampaignPersistenceAdapter(repository, new CampaignEntityMapperImpl());

        assertThatThrownBy(() -> adapter.save(Campaign.builder().id(id).slug("syn").name("SYN").ced(Campaign.START).build()))
                .isInstanceOf(ConcurrentChangeException.class);
    }
}
