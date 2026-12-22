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
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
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
 * The history of a user profile as sub-resource of the profile (ADR-006, ADR-008, ADR-053, ADR-056). Only a caller who
 * sees the profile reads or extends its history. The owner of the profile, decided by the identity (issuer and
 * subject) of the caller and never by the user name, controls it and reads its {@code private} entries. Thin
 * controller: the use cases decide which profile the caller sees and which entries the caller reads and adds.
 */
@RestController
@RequestMapping(
        value = UserProfileApiController.BASE + "/{id}/history",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class UserProfileHistoryApiController {
    private final UserProfileQuery profiles;
    private final HistoryQuery query;
    private final HistoryCommand command;
    private final HistoryApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the id of the profile.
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
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return mapper.toPage(query.history(UserProfileQuery.historyOwner(profiles.get(id, caller), caller),
                mapper.toType(type), includeDeleted,
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)), caller));
    }

    /**
     * @param id             the id of the profile.
     * @param body           the type and the text of the entry.
     * @param authentication the caller.
     * @return the stored entry.
     */
    @PostMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    @ResponseStatus(HttpStatus.CREATED)
    public HistoryEntryDto add(
            @PathVariable final UUID id,
            @RequestBody final HistoryEntryWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return mapper.toDto(command.add(UserProfileQuery.historyOwner(profiles.get(id, caller), caller),
                mapper.toType(body.type()), body.data(), caller));
    }
}
