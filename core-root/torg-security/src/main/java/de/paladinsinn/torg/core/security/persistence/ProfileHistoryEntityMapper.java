/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the history events of the user profiles between the domain model and the JPA entity (ADR-014, ADR-064).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ProfileHistoryEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    ProfileHistoryEvent toDomain(TorgUserProfileHistoryEntity entity);

    /**
     * @param event the domain model.
     * @return a new, not yet persisted entity.
     */
    TorgUserProfileHistoryEntity toEntity(ProfileHistoryEvent event);
}
