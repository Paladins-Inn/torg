/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the user profiles between the domain model and the JPA entity (ADR-014, ADR-064). The attributes are left to
 * the adapter, which encrypts and decrypts the encrypted ones.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserProfileEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model without attributes.
     */
    @Mapping(target = "attributes", ignore = true)
    UserProfile toDomain(TorgUserProfileEntity entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity without attributes.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "attributes", ignore = true)
    TorgUserProfileEntity toEntity(UserProfile model);

    /**
     * Transfers the domain state into a stored entity; id, version, creation time, the OpenID Connect identity, and the
     * attributes stay.
     *
     * @param model  the domain model.
     * @param entity the stored entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "issuer", ignore = true)
    @Mapping(target = "subject", ignore = true)
    @Mapping(target = "attributes", ignore = true)
    void update(UserProfile model, @MappingTarget TorgUserProfileEntity entity);
}
