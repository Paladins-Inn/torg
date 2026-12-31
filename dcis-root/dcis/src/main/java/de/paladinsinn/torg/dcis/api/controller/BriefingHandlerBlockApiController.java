/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.BlockedHandlerWriteDto;
import de.paladinsinn.torg.dcis.api.dto.BriefingHandlerBlocksDto;
import de.paladinsinn.torg.dcis.api.mapper.BriefingHandlerBlockApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The handlers blocked from a briefing as REST sub-resource (ADR-006, ADR-008, ADR-056). Every request needs a login;
 * the use cases decide: the commander of the briefing, {@code JUDGE}, and {@code ADMIN} read and change the blocks, a
 * caller who sees the briefing but does not manage it gets 403, and a briefing that the caller may not see answers 404.
 * Thin controller: HTTP mapping only.
 */
@RestController
@RequestMapping(
        value = BriefingHandlerBlockApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class BriefingHandlerBlockApiController {
    /** The path of the handler blocks of a briefing. */
    public static final String BASE = "/api/briefing/{id}/blocked-handlers";

    private final BriefingHandlerBlockQuery query;
    private final BriefingHandlerBlockCommand command;
    private final BriefingHandlerBlockApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any; it must be the faction of the briefing.
     * @param authentication the caller.
     * @return the blocked handlers and the handlers that the caller may block.
     */
    @GetMapping
    public BriefingHandlerBlocksDto list(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication) {
        return blocks(id, faction, callers.from(authentication));
    }

    /**
     * Blocks a handler and removes the registrations of the operatives of the handler; a blocked handler stays blocked.
     *
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param body           the handler.
     * @param authentication the caller: the commander, {@code JUDGE}, or {@code ADMIN}.
     * @return the handler blocks after the change.
     */
    @PostMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public BriefingHandlerBlocksDto block(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestBody final BlockedHandlerWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        command.block(faction, id, body.handler(), caller);
        return blocks(id, faction, caller);
    }

    /**
     * Lifts the block of a handler; a handler who is not blocked changes nothing.
     *
     * @param id             the briefing id.
     * @param handler        the id of the user profile of the handler.
     * @param faction        the faction named by the request, if any.
     * @param authentication the caller: the commander, {@code JUDGE}, or {@code ADMIN}.
     * @return the handler blocks after the change.
     */
    @DeleteMapping("/{handler}")
    public BriefingHandlerBlocksDto unblock(
            @PathVariable final UUID id,
            @PathVariable final UUID handler,
            @RequestParam(required = false) final String faction,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        command.unblock(faction, id, handler, caller);
        return blocks(id, faction, caller);
    }

    private BriefingHandlerBlocksDto blocks(final UUID id, final String faction, final OperativeCaller caller) {
        return mapper.toBlocks(query.blockedHandlers(faction, id, caller), query.blockableHandlers(faction, id, caller));
    }
}
