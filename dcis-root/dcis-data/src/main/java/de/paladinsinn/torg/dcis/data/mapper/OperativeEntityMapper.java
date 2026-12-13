/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps operatives between the domain model and the JPA entities (ADR-014). Domain and entity classes share their
 * simple names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = de.paladinsinn.torg.codex.domain.model.CosmReference.class)
public interface OperativeEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "historyEntry", ignore = true) // Lombok @Singular adder; "history" is mapped as a whole
    @Mapping(target = "cosm", expression = "java(new CosmReference(entity.getCosmId(), entity.getCosmName()))")
    de.paladinsinn.torg.dcis.domain.model.Operative toDomain(de.paladinsinn.torg.dcis.data.model.Operative entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "cosmId", source = "cosm.id")
    @Mapping(target = "cosmName", source = "cosm.name")
    de.paladinsinn.torg.dcis.data.model.Operative toEntity(de.paladinsinn.torg.dcis.domain.model.Operative model);

    /**
     * Transfers the domain state into an already persisted entity; id, version and creation time are kept.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "cosmId", source = "cosm.id")
    @Mapping(target = "cosmName", source = "cosm.name")
    void update(de.paladinsinn.torg.dcis.domain.model.Operative model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Operative entity);

    /**
     * @param entity the embeddable.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry toDomain(
            de.paladinsinn.torg.dcis.data.model.OperativeHistoryEntry entity);

    /**
     * @param model the domain model.
     * @return the embeddable.
     */
    de.paladinsinn.torg.dcis.data.model.OperativeHistoryEntry toEntity(
            de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry model);
}
