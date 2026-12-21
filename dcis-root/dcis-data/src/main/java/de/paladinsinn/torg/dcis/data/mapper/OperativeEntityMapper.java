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
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface OperativeEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "historyEntry", ignore = true) // Lombok @Singular adder; "history" is mapped as a whole
    @Mapping(target = "reportEntry", ignore = true) // Lombok @Singular adder; "reports" is mapped as a whole
    @Mapping(target = "faction", source = "factionSlug")
    @Mapping(target = "cosm", source = "cosmSlug")
    de.paladinsinn.torg.dcis.domain.model.Operative toDomain(de.paladinsinn.torg.dcis.data.model.Operative entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "factionSlug", source = "faction")
    @Mapping(target = "cosmSlug", source = "cosm")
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
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "factionSlug", source = "faction")
    @Mapping(target = "cosmSlug", source = "cosm")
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

    /**
     * @param entity the embeddable.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.OperativeReportEntry toDomain(
            de.paladinsinn.torg.dcis.data.model.OperativeReportEntry entity);

    /**
     * @param model the domain model.
     * @return the embeddable.
     */
    de.paladinsinn.torg.dcis.data.model.OperativeReportEntry toEntity(
            de.paladinsinn.torg.dcis.domain.model.OperativeReportEntry model);
}
