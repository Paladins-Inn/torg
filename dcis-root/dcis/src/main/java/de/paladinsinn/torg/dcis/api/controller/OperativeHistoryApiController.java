/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.HistoryEntryDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryEntryWriteDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryPageDto;
import de.paladinsinn.torg.dcis.api.mapper.HistoryApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The history of an operative as sub-resource of the operative (ADR-006, ADR-008, ADR-043, ADR-053). The operative
 * decides the faction; a request that names another faction gets 404. Thin controller: the history service decides
 * which entries the caller reads and which entries the caller adds; the operative use case adds the rule of the frozen
 * operative (ADR-041).
 */
@RestController
@RequestMapping(
        value = "/api/operative/{id}/history",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class OperativeHistoryApiController {
    private final OperativeQuery operatives;
    private final HistoryQuery query;
    private final OperativeCommand command;
    private final HistoryApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param type           only entries of this type ({@code public}, {@code private}, or {@code secret}).
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication the caller, if any.
     * @return a page of the entries the caller may read, newest first.
     */
    @GetMapping
    public HistoryPageDto history(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toPage(query.history(HistoryOwner.of(require(id, faction)), mapper.toType(type), includeDeleted,
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)),
                callers.from(authentication)));
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param body           the type and the text of the entry.
     * @param authentication the caller.
     * @return the stored entry.
     */
    @PostMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    @ResponseStatus(HttpStatus.CREATED)
    public HistoryEntryDto add(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestBody final HistoryEntryWriteDto body,
            final Authentication authentication) {
        return mapper.toDto(command.addHistory(require(id, faction), mapper.toType(body.type()), body.data(),
                callers.from(authentication)));
    }

    private Operative require(final UUID id, final String faction) {
        return operatives.findByIdForRequest(id, faction)
                .orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }
}
