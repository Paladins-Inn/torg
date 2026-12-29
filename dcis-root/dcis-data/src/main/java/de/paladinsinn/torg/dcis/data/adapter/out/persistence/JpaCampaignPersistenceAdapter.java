/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.CampaignEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignRepository;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Stores the campaign with JPA (ADR-062). */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaCampaignPersistenceAdapter implements CampaignPersistencePort {
    @NonNull
    private final CampaignRepository repository;
    @NonNull
    private final CampaignEntityMapper mapper;

    @Override
    public Optional<Campaign> findBySlug(final String slug) {
        return repository.findBySlug(slug).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public Campaign save(final Campaign campaign) {
        var entity = repository.findById(campaign.getId()).orElseGet(de.paladinsinn.torg.dcis.data.model.Campaign::new);
        // Optimistic locking: another user may have changed the campaign since the change was read.
        if (campaign.getVersion() != null && !campaign.getVersion().equals(entity.getVersion())) {
            log.info("Campaign not saved: changed by another user. campaign={}, expected={}, actual={}",
                    campaign.getSlug(), campaign.getVersion(), entity.getVersion());
            throw new ConcurrentChangeException(HistoryOwnerType.CAMPAIGN, campaign.getId(), campaign.getVersion(),
                    entity.getVersion());
        }
        mapper.transfer(campaign, entity);
        try {
            return mapper.toDomain(repository.saveAndFlush(entity));
        } catch (ObjectOptimisticLockingFailureException changed) {
            // Another transaction committed a change after the entity was read in this one (@Version of DcisEntity).
            log.info("Campaign not saved: changed by another user while saving. campaign={}", campaign.getSlug());
            throw new ConcurrentChangeException(HistoryOwnerType.CAMPAIGN, campaign.getId(), campaign.getVersion(), null);
        }
    }
}
