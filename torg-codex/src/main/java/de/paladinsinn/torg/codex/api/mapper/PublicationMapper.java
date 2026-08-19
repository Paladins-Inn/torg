/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;
import de.paladinsinn.torg.codex.api.dto.PublicationDetailDto;
import de.paladinsinn.torg.codex.api.dto.PublicationSummaryDto;
import de.paladinsinn.torg.codex.domain.model.Publication;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
@Mapper(componentModel = "spring")
public interface PublicationMapper {
    PublicationSummaryDto toSummary(Publication publication);

    @Mapping(target = "coverURL", expression = "java(publication.coverURL())")
    PublicationDetailDto toDetail(Publication publication);
}
