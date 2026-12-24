/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.data.model.FactionXpAccount;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the XP accounts of the factions between the domain model and the JPA entity (ADR-014, ADR-062). The entity
 * holds no slug; the use cases add it from the faction.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface FactionXpEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model without slug.
     */
    @Mapping(target = "slug", ignore = true)
    FactionXp toDomain(FactionXpAccount entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    FactionXpAccount toEntity(FactionXp model);

    /**
     * Transfers the balance into an already persisted entity; faction, version, and creation time are kept.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "faction", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    void update(FactionXp model, @MappingTarget FactionXpAccount entity);
}
