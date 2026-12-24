/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.data.model.FactionImageColumns;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps factions between the domain model and the JPA entities (ADR-014). Domain and entity classes share their simple
 * names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface FactionEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.Faction toDomain(de.paladinsinn.torg.dcis.data.model.Faction entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    de.paladinsinn.torg.dcis.data.model.Faction toEntity(de.paladinsinn.torg.dcis.domain.model.Faction model);

    /**
     * Transfers the domain state into an already persisted entity; id, version, creation time, slug, and cosm are kept.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "slug", ignore = true) // the slug never changes (ADR-043)
    @Mapping(target = "cosm", ignore = true) // the cosm never changes
    @Mapping(target = "cosmId", ignore = true) // neither does its ID
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    void update(de.paladinsinn.torg.dcis.domain.model.Faction model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Faction entity);

    /**
     * @param columns the columns of one image of the faction; {@code null} or without image id for none.
     * @return the image of the faction; {@code null} for none (ADR-042).
     */
    default FactionImage toImage(final FactionImageColumns columns) {
        return columns == null || columns.getImageId() == null ? null
                : new FactionImage(columns.getImageId(), columns.getSourceUrl(), columns.getAlt());
    }

    /**
     * @param image the image of the faction; {@code null} for none.
     * @return the columns of the image; {@code null} for none, so that all columns are {@code NULL}.
     */
    default FactionImageColumns toColumns(final FactionImage image) {
        if (image == null) {
            return null;
        }
        FactionImageColumns columns = new FactionImageColumns();
        columns.setImageId(image.imageId());
        columns.setSourceUrl(image.sourceUrl());
        columns.setAlt(image.alt());
        return columns;
    }
}
