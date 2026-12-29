/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.mapper;

import de.paladinsinn.torg.cen.data.model.CampaignEntity;
import de.paladinsinn.torg.cen.domain.Campaign;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the copy of the campaign (ADR-014).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CampaignEntityMapper {
    /**
     * @param entity the stored campaign.
     * @return the domain object.
     */
    Campaign toDomain(CampaignEntity entity);
}
