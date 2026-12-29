/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.HistoryChangesDto;
import de.paladinsinn.torg.dcis.api.mapper.HistoryApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryEntryNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The values before and after the action of a history entry of an operative (ADR-053, ADR-066), a sub-resource of the entry.
 * Public like the history; the use case leaves out what the caller may not see.
 */
@RestController
@RequiredArgsConstructor
public class OperativeHistoryChangesApiController {
    private final OperativeQuery operatives;
    private final HistoryChangeQuery query;
    private final HistoryApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the operative id.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the caller, if any.
     * @return the changes that the caller may see.
     */
    @GetMapping(value = "/api/operative/{id}/history/{entry}/changes",
            produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public HistoryChangesDto changes(
            @PathVariable final UUID id,
            @PathVariable final UUID entry,
            @RequestParam(required = false) final String faction,
            final Authentication authentication) {
        HistoryOwner owner = HistoryOwner.of(operatives.findByIdForRequest(id, faction)
                .orElseThrow(() -> new OperativeNotFoundException(faction, id)));
        return mapper.toChangesDto(query.changes(owner, entry, callers.from(authentication))
                .orElseThrow(() -> new HistoryEntryNotFoundException(entry)));
    }
}
