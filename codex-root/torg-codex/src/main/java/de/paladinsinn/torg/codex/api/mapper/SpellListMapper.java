/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;
import de.paladinsinn.torg.codex.api.dto.SpellListDetailDto;
import de.paladinsinn.torg.codex.api.dto.SpellListSummaryDto;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
@Mapper(componentModel = "spring", uses = TorgMappingSupport.class)
public interface SpellListMapper {
    @Mapping(target = "cosm", source = "cosms")
    @Mapping(target = "publications", source = "products")
    SpellListSummaryDto toSummary(SpellList spellList);
    @Mapping(target = "cosm", source = "cosms")
    @Mapping(target = "unlockingPerk", source = "unlockingPerks", qualifiedByName = "foldSlugs")
    @Mapping(target = "publications", source = "products")
    @Mapping(target = "notes", qualifiedByName = "censorText")
    @Mapping(target = "text", qualifiedByName = "censorText")
    SpellListDetailDto toDetail(SpellList spellList, @Context Censor censor);
}
