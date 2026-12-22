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
 * Maps notes to operatives between the domain model and the JPA entities (ADR-014). Domain and entity classes share their simple
 * names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR, uses = PeriodMapping.class)
public interface NoteToOperativesEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "faction", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    de.paladinsinn.torg.dcis.domain.model.NoteToOperatives toDomain(de.paladinsinn.torg.dcis.data.model.NoteToOperatives entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    de.paladinsinn.torg.dcis.data.model.NoteToOperatives toEntity(de.paladinsinn.torg.dcis.domain.model.NoteToOperatives model);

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
    void update(de.paladinsinn.torg.dcis.domain.model.NoteToOperatives model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.NoteToOperatives entity);

}
