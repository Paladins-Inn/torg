/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.OperativeDetailDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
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
 * The operatives of one faction (tenant) as REST resource (ADR-006, ADR-008, ADR-043). Thin controller: HTTP mapping
 * only, every decision is made by the use cases.
 */
@RestController
@RequestMapping(
        value = "/api/factions/{faction}/operatives",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class OperativeApiController {
    /** The media type of version 1 of the DCIS API (IANA PEN 33132, ADR-008). */
    public static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    /** The largest page the API delivers. */
    static final int MAX_PAGE_SIZE = 100;

    private final OperativeQuery query;
    private final OperativeCommand command;
    private final OperativeApiMapper mapper;
    private final OperativeCallerFactory callers;
    private final Factions factions;
    private final MessageLocalizer t;

    /**
     * @param faction        the faction (tenant).
     * @param q              text searched in the name.
     * @param cosm           the cosm slug.
     * @param clearance      the clearance level (alpha ... omega).
     * @param includeRetired whether retired operatives are listed.
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return a page of operatives.
     */
    @GetMapping
    public OperativePageDto list(
            @PathVariable final String faction,
            @RequestParam(required = false) final String q,
            @RequestParam(required = false) final String cosm,
            @RequestParam(required = false) final String clearance,
            @RequestParam(defaultValue = "false") final boolean includeRetired,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication,
            final HttpServletRequest request) {
        factions.require(faction);
        ClearanceLevel level = clearance == null || clearance.isBlank() ? null : ClearanceLevel.fromDb(clearance);
        var result = query.search(faction, new OperativeFilter(q, cosm, level, includeRetired),
                new PageRequest(page, Math.min(size, MAX_PAGE_SIZE)));
        return mapper.toPage(result, context(authentication, request));
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return the operative.
     */
    @GetMapping("/{id}")
    public OperativeDetailDto get(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        return mapper.toDetail(require(faction, id), context(authentication, request));
    }

    /**
     * @param faction        the faction (tenant).
     * @param body           the fields of the new operative.
     * @param authentication the caller.
     * @param request        the request.
     * @return the created operative with its location.
     */
    @PostMapping(consumes = {MEDIA_TYPE, "application/json"})
    public ResponseEntity<OperativeDetailDto> create(
            @PathVariable final String faction,
            @RequestBody final OperativeWriteDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        factions.require(faction);
        OperativeCaller caller = callers.from(authentication);
        // The id is never chosen by the client.
        Operative fresh = query.newOperative(faction, caller.name());
        Operative saved = command.save(faction, mapper.apply(body, fresh, request.getContextPath()), caller);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(mapper.toDetail(saved, context(authentication, request)));
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param body           the new fields.
     * @param authentication the caller.
     * @param request        the request.
     * @return the changed operative.
     */
    @PutMapping(value = "/{id}", consumes = {MEDIA_TYPE, "application/json"})
    public OperativeDetailDto update(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            @RequestBody final OperativeWriteDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        // Saving an id that exists nowhere would create an operative, so the target has to exist first.
        Operative stored = require(faction, id);
        Operative saved = command.save(faction, mapper.apply(body, stored, request.getContextPath()),
                callers.from(authentication));
        return mapper.toDetail(saved, context(authentication, request));
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the caller.
     * @param request        the request.
     * @return the retired operative.
     */
    @PostMapping("/{id}/retirement")
    public OperativeDetailDto retire(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        factions.require(faction);
        return mapper.toDetail(command.retire(faction, id, callers.from(authentication)),
                context(authentication, request));
    }

    /**
     * Deleting an operative pseudonymizes it (ADR-041).
     *
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the caller.
     * @return no content.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> pseudonymize(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication) {
        factions.require(faction);
        command.pseudonymize(faction, id, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    private Operative require(final String faction, final UUID id) {
        factions.require(faction);
        return query.findById(faction, id).orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }

    private ApiContext context(final Authentication authentication, final HttpServletRequest request) {
        return new ApiContext(t, callers.from(authentication), request.getContextPath());
    }
}
