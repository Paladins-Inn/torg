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
 * Maps debriefs and the debriefs of their operatives between the domain model and the JPA entities (ADR-014).
 * Domain and entity classes share their simple names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DebriefEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "operativeDebrief", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    de.paladinsinn.torg.dcis.domain.model.Debrief toDomain(de.paladinsinn.torg.dcis.data.model.Debrief entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    de.paladinsinn.torg.dcis.data.model.Debrief toEntity(de.paladinsinn.torg.dcis.domain.model.Debrief model);

    /**
     * Transfers the domain state into an already persisted entity; id, version, and creation time are kept.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    void update(de.paladinsinn.torg.dcis.domain.model.Debrief model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Debrief entity);

    /**
     * @param entity the embeddable.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.OperativeDebrief toDomain(
            de.paladinsinn.torg.dcis.data.model.OperativeDebrief entity);

    /**
     * @param model the domain model.
     * @return the embeddable.
     */
    de.paladinsinn.torg.dcis.data.model.OperativeDebrief toEntity(
            de.paladinsinn.torg.dcis.domain.model.OperativeDebrief model);
}
