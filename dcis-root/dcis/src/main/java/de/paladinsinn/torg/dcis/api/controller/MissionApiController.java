/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.MissionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.MissionWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/**
 * The missions as REST resource (ADR-006, ADR-007, ADR-008, ADR-043). The faction (tenant) is never part of the path:
 * lists and creation use the query parameter {@code faction} (default {@code dcis.catalog.default-faction}); one
 * mission is identified by its id, and a request that names a faction the mission is not assigned to gets the same 404
 * as for a missing mission. Published missions are public; {@code ORGA}, {@code JUDGE}, and {@code ADMIN} also read
 * unpublished and, on request, deleted missions, change and restore missions; {@code ORGA} and {@code ADMIN} create
 * and delete them ({@code MissionVisibility}). Thin controller: HTTP mapping only, every decision is made by the use
 * cases.
 */
@RestController
@RequestMapping(
        value = MissionApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class MissionApiController {
    /** The path of the mission resource. */
    public static final String BASE = "/api/mission";
    /** The path of one mission. */
    static final String BY_ID = "/{id}";

    private final MissionQuery query;
    private final MissionCommand command;
    private final MissionApiMapper mapper;
    private final OperativeCallerFactory callers;
    private final Factions factions;

    /**
     * @param faction        the faction (tenant); {@code null} for the default faction.
     * @param q              text searched in the name.
     * @param includeDeleted whether deleted missions are listed too; {@code ORGA}, {@code JUDGE}, and {@code ADMIN}
     *                       only (ADR-007).
     * @param page           the zero based page.
     * @param size           the page size, at most {@value OperativeApiController#MAX_PAGE_SIZE}.
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return a page of the missions of the faction that the caller may see, the latest start first.
     */
    @GetMapping
    public MissionPageDto list(
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String q,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication,
            final HttpServletRequest request) {
        String text = q == null || q.isBlank() ? null : q;
        var result = query.search(factions.resolve(faction), new MissionFilter(text, includeDeleted),
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)),
                callers.from(authentication));
        return mapper.toPage(result, request.getContextPath());
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any; the mission must be assigned to it.
     * @param includeDeleted whether a deleted mission is returned too; {@code ORGA}, {@code JUDGE}, and {@code ADMIN}
     *                       only (ADR-007).
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return the mission.
     */
    @GetMapping(BY_ID)
    public MissionDetailDto get(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            final Authentication authentication,
            final HttpServletRequest request) {
        return mapper.toDetail(require(id, faction, includeDeleted, callers.from(authentication)),
                request.getContextPath());
    }

    /**
     * @param faction        the faction (tenant) the new mission is assigned to if the body names no factions;
     *                       {@code null} for the default faction.
     * @param body           the fields of the new mission.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @param request        the request.
     * @return the created mission with its location.
     */
    @PostMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public ResponseEntity<MissionDetailDto> create(
            @RequestParam(required = false) final String faction,
            @RequestBody final MissionWriteDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        Mission draft = query.newMission(factions.resolve(faction));
        // The id and the version are never chosen by the client.
        Mission saved = command.create(mapper.apply(body, draft, request.getContextPath()).toBuilder().version(null)
                .build(), body.historyEntry(), callers.from(authentication));
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().replaceQuery(null).path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(mapper.toDetail(saved, request.getContextPath()));
    }

    /**
     * Changes a mission. The version of the body is the version the caller read; a different stored version answers
     * 409.
     *
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any; the mission must be assigned to it.
     * @param body           the new fields.
     * @param authentication the caller; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @param request        the request.
     * @return the changed mission.
     */
    @PutMapping(value = BY_ID, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public MissionDetailDto update(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestBody final MissionWriteDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        Mission stored = require(id, faction, false, caller);
        Mission saved = command.update(faction, id, mapper.apply(body, stored, request.getContextPath()),
                body.historyEntry(), caller);
        return mapper.toDetail(saved, request.getContextPath());
    }

    /**
     * Deletes a mission (soft delete): it gets a deletion timestamp and can be restored. A missing or deleted mission
     * answers 204 as well, without a change.
     *
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any; the mission must be assigned to it.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @return no content.
     */
    @DeleteMapping(BY_ID)
    public ResponseEntity<Void> delete(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication) {
        command.delete(faction, id, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any; the mission must be assigned to it.
     * @param authentication the caller; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @param request        the request.
     * @return the active mission; an active mission stays unchanged.
     */
    @PostMapping(BY_ID + "/restore")
    public MissionDetailDto restore(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        return mapper.toDetail(command.restore(faction, id, callers.from(authentication)), request.getContextPath());
    }

    private Mission require(final UUID id, final String faction, final boolean includeDeleted,
                            final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, includeDeleted, caller)
                .orElseThrow(() -> new MissionNotFoundException(faction, id));
    }
}
