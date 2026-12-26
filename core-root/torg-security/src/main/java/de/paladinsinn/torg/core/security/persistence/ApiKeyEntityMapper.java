/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.ApiKey;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the API keys between the domain model and the JPA entity (ADR-014, ADR-061, ADR-064).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ApiKeyEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    ApiKey toDomain(TorgApiKeyEntity entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    TorgApiKeyEntity toEntity(ApiKey model);

    /**
     * Copies what a change of a key changes onto the stored entity: the description, the roles, the expiry, the rate
     * limit, and the time of the change. The identity, the digest, the creation, the last use, and the version stay.
     *
     * @param model  the changed domain model.
     * @param entity the stored entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "ownerProfileId", ignore = true)
    @Mapping(target = "prefix", ignore = true)
    @Mapping(target = "secretHash", ignore = true)
    @Mapping(target = "digestKeyId", ignore = true)
    @Mapping(target = "lastUsed", ignore = true)
    void update(ApiKey model, @MappingTarget TorgApiKeyEntity entity);
}
