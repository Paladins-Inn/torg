/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;
import de.paladinsinn.torg.codex.api.dto.PowerListDetailDto;
import de.paladinsinn.torg.codex.api.dto.PowerListSummaryDto;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
@Mapper(componentModel = "spring", uses = TorgMappingSupport.class)
public interface PowerListMapper {
    @Mapping(target = "cosm", source = "cosms")
    @Mapping(target = "publications", source = "products")
    PowerListSummaryDto toSummary(PowerList powerList);
    @Mapping(target = "cosm", source = "cosms")
    @Mapping(target = "unlockingPerk", source = "unlockingPerks", qualifiedByName = "foldSlugs")
    @Mapping(target = "publications", source = "products")
    @Mapping(target = "notes", qualifiedByName = "censorText")
    @Mapping(target = "text", qualifiedByName = "censorText")
    PowerListDetailDto toDetail(PowerList powerList, @Context Censor censor);
}
