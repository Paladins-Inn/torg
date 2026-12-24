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
 * Maps the API keys between the domain model and the JPA entities (ADR-014, ADR-061). Domain and entity classes share
 * their simple names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ApiKeyEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.ApiKey toDomain(de.paladinsinn.torg.dcis.data.model.ApiKey entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    de.paladinsinn.torg.dcis.data.model.ApiKey toEntity(de.paladinsinn.torg.dcis.domain.model.ApiKey model);

    /**
     * Copies what a change of a key changes onto the stored entity: the description, the roles, the expiry, and the
     * rate limit. The identity, the digest, the times, and the version stay.
     *
     * @param model  the changed domain model.
     * @param entity the stored entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "modified", ignore = true)
    @Mapping(target = "ownerProfileId", ignore = true)
    @Mapping(target = "prefix", ignore = true)
    @Mapping(target = "secretHash", ignore = true)
    @Mapping(target = "digestKeyId", ignore = true)
    @Mapping(target = "lastUsed", ignore = true)
    void update(de.paladinsinn.torg.dcis.domain.model.ApiKey model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.ApiKey entity);
}
