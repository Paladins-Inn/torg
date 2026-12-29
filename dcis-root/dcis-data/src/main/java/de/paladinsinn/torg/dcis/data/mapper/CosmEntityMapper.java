/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/** Maps the cosms between the domain and JPA (ADR-014, ADR-043). */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CosmEntityMapper {
    /**
     * @param entity the entity.
     * @return the cosm.
     */
    de.paladinsinn.torg.dcis.domain.model.Cosm toDomain(de.paladinsinn.torg.dcis.data.model.Cosm entity);

    /**
     * @param cosm   the cosm.
     * @param entity the new or stored entity to fill.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "modified", ignore = true)
    void update(de.paladinsinn.torg.dcis.domain.model.Cosm cosm,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Cosm entity);
}
