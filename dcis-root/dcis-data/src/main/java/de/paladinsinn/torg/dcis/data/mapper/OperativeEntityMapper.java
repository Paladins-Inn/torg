/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.domain.model.NewsConsent;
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
    @Mapping(target = "faction", source = "factionSlug")
    @Mapping(target = "cosm", source = "cosmSlug")
    @Mapping(target = "newsConsent", source = "entity")
    de.paladinsinn.torg.dcis.domain.model.Operative toDomain(de.paladinsinn.torg.dcis.data.model.Operative entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "factionSlug", source = "faction")
    @Mapping(target = "cosmSlug", source = "cosm")
    @Mapping(target = "newsConsentSince", source = "newsConsent.since")
    @Mapping(target = "newsConsentDeclaration", source = "newsConsent.declaration")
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
    @Mapping(target = "newsConsentSince", source = "newsConsent.since")
    @Mapping(target = "newsConsentDeclaration", source = "newsConsent.declaration")
    void update(de.paladinsinn.torg.dcis.domain.model.Operative model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Operative entity);

    /**
     * @param entity the entity.
     * @return the consent to the naming in Core Earth News; {@code null} if one of its two columns is empty.
     */
    default NewsConsent newsConsentOf(final de.paladinsinn.torg.dcis.data.model.Operative entity) {
        return entity.getNewsConsentSince() == null || entity.getNewsConsentDeclaration() == null ? null
                : new NewsConsent(entity.getNewsConsentSince(), entity.getNewsConsentDeclaration());
    }
}
