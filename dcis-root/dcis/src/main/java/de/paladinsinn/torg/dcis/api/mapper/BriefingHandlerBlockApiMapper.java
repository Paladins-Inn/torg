/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.BlockedHandlerDto;
import de.paladinsinn.torg.dcis.api.dto.BriefingHandlerBlocksDto;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * Maps the handlers blocked from a briefing to the DTOs of its sub-resource (ADR-014, ADR-056).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BriefingHandlerBlockApiMapper {
    /**
     * @param entry a handler.
     * @return its representation.
     */
    BlockedHandlerDto toDto(HandlerEntry entry);

    /**
     * @param blocked   the blocked handlers in the order of the use case.
     * @param blockable the handlers that the caller may block in the order of the use case.
     * @return the handler blocks.
     */
    default BriefingHandlerBlocksDto toBlocks(final List<HandlerEntry> blocked, final List<HandlerEntry> blockable) {
        return new BriefingHandlerBlocksDto(blocked.stream().map(this::toDto).toList(),
                blockable.stream().map(this::toDto).toList());
    }
}
