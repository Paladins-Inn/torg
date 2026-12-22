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
 * Maps user profiles between the domain model and the JPA entities (ADR-014, ADR-056). Domain and entity classes
 * share their simple names, so fully qualified names are used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserProfileEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.UserProfile toDomain(de.paladinsinn.torg.dcis.data.model.UserProfile entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    de.paladinsinn.torg.dcis.data.model.UserProfile toEntity(de.paladinsinn.torg.dcis.domain.model.UserProfile model);

    /**
     * Transfers the domain state into an already persisted entity; id, version, creation time, and the OpenID Connect
     * identity are kept.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "issuer", ignore = true) // the identity never changes (ADR-056)
    @Mapping(target = "subject", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    void update(de.paladinsinn.torg.dcis.domain.model.UserProfile model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.UserProfile entity);
}
