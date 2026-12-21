/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps history entries between the domain model and the JPA entity (ADR-014, ADR-053). Domain and entity classes
 * share their simple names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface HistoryEntryEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.HistoryEntry toDomain(
            de.paladinsinn.torg.dcis.data.model.HistoryEntry entity);

    /**
     * @param model the domain model; its {@code modified} equals its {@code created}.
     * @return the entity.
     */
    de.paladinsinn.torg.dcis.data.model.HistoryEntry toEntity(de.paladinsinn.torg.dcis.domain.model.HistoryEntry model);
}
