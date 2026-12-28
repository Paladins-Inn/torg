/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.mapper;

import de.paladinsinn.torg.cen.data.model.SourceEntity;
import de.paladinsinn.torg.cen.domain.SourceObject;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the source copies between the domain model and the JPA entity (ADR-014, ADR-065).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = {de.paladinsinn.torg.cen.domain.SourceRef.class, de.paladinsinn.torg.cen.domain.SourceKind.class})
public interface SourceEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "ref",
            expression = "java(new SourceRef(SourceKind.valueOf(entity.getKey().getKind()), entity.getKey().getSourceId()))")
    SourceObject toDomain(SourceEntity entity);

    /**
     * Transfers the domain state into an entity; the key, the row version, and the times of the events are set by
     * the adapter.
     *
     * @param source the domain model.
     * @param entity the entity.
     */
    @Mapping(target = "key", ignore = true)
    @Mapping(target = "rowVersion", ignore = true)
    @Mapping(target = "received", ignore = true)
    @Mapping(target = "consentEnded", ignore = true)
    @Mapping(target = "fingerprint", expression = "java(source.fingerprint())")
    void update(SourceObject source, @MappingTarget SourceEntity entity);
}
