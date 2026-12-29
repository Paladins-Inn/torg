/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.adapter;

import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.data.mapper.CampaignEntityMapper;
import de.paladinsinn.torg.cen.data.repository.CenCampaignRepository;
import de.paladinsinn.torg.cen.domain.Campaign;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

/**
 * Persistence adapter of the copy of the campaign (ADR-065).
 */
@Transactional(readOnly = true)
public class JpaCampaignPersistenceAdapter implements CampaignPersistencePort {
    private final CenCampaignRepository repository;
    private final CampaignEntityMapper mapper;

    /**
     * @param repository the repository.
     * @param mapper     the mapper.
     */
    public JpaCampaignPersistenceAdapter(final CenCampaignRepository repository, final CampaignEntityMapper mapper) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Optional<Campaign> find() {
        return repository.findById(Campaign.ONLY_SLUG).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public boolean advance(final Campaign campaign) {
        return repository.advance(campaign.slug(), campaign.version(), campaign.ced()) > 0;
    }
}
