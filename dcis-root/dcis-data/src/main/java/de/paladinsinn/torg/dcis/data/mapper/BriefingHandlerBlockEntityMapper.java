/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.data.model.BriefingHandlerBlock;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the handlers blocked from a briefing between the domain model and the JPA entity (ADR-014, ADR-056).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BriefingHandlerBlockEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock toDomain(BriefingHandlerBlock entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    BriefingHandlerBlock toEntity(de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock model);
}
