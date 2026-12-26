/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.LinkCode;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the one-time link codes between the domain model and the JPA entity (ADR-014, ADR-064).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LinkCodeEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    LinkCode toDomain(TorgLinkCodeEntity entity);

    /**
     * @param code the domain model.
     * @return a new, not yet persisted entity.
     */
    TorgLinkCodeEntity toEntity(LinkCode code);
}
