/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;

import de.paladinsinn.torg.codex.api.dto.FactionDetailDto;
import de.paladinsinn.torg.codex.api.dto.FactionSummaryDto;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.model.Faction;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Converts factions into their reader DTOs (ADR-014); the text is censored for the caller. */
@Mapper(componentModel = "spring", uses = TorgMappingSupport.class)
public interface FactionMapper {
    @Mapping(target = "cosm", qualifiedByName = "cosmRef")
    @Mapping(target = "publications", source = "products")
    FactionSummaryDto toSummary(Faction faction);

    @Mapping(target = "cosm", qualifiedByName = "cosmRef")
    @Mapping(target = "publications", source = "products")
    @Mapping(target = "text", qualifiedByName = "censorText")
    @Mapping(target = "logoUrl", source = "logo", qualifiedByName = "imageAddress")
    @Mapping(target = "faviconUrl", source = "favicon", qualifiedByName = "imageAddress")
    @Mapping(target = "iconUrl", source = "icon", qualifiedByName = "imageAddress")
    FactionDetailDto toDetail(Faction faction, @Context Censor censor);
}
