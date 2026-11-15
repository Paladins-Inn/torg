/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;

import de.paladinsinn.torg.codex.api.dto.EntryTeaserDto;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps a domain purchase teaser to its {@code 403} response body (ADR-019).
 */
@Mapper(componentModel = "spring", uses = TorgMappingSupport.class, injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface EntryTeaserMapper {

    /**
     * Maps a teaser.
     *
     * @param teaser the domain teaser
     * @return the teaser DTO with sorted granting products
     */
    @Mapping(target = "type", source = "type", qualifiedByName = "areaTag")
    @Mapping(target = "requiredProducts", source = "requiredProducts", qualifiedByName = "requiredProducts")
    EntryTeaserDto toDto(EntryAccess.Teaser<?> teaser);
}
