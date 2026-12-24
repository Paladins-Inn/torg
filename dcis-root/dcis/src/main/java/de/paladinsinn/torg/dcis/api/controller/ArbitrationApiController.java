/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.ArbitrationBlockWriteDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationConcludeDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationDetailDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationJudgeWriteDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationMayStartDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationPageDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.ArbitrationApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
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
 * The arbitrations as REST resource (ADR-006, ADR-007, ADR-008, ADR-060). Arbitrations are global: the resource has no
 * faction parameter. Every request needs a login; the use cases decide what the caller reads and changes: parties and
 * the starter read their arbitrations, {@code JUDGE} and {@code ADMIN} read all of them, the preceding judge and
 * {@code ADMIN} change, conclude, and restore, only {@code ADMIN} deletes and assigns a judge by hand, and
 * {@code JUDGE} and {@code ADMIN} manage the arbitration-blocklist. Thin controller: HTTP mapping only.
 */
@RestController
@RequestMapping(
        value = ArbitrationApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class ArbitrationApiController {
    /** The path of the arbitration resource. */
    public static final String BASE = "/api/arbitration";
    private static final String BY_ID = "/{id}";
    private static final String CONSUMES_JSON = OperativeApiController.MEDIA_TYPE;

    private final ArbitrationQuery query;
    private final ArbitrationCommand command;
    private final ArbitrationApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param includeConcluded whether concluded arbitrations are listed too.
     * @param includeDeleted   whether deleted arbitrations are listed too; {@code ADMIN}, {@code JUDGE}, and
     *                         {@code ORGA} only (ADR-007).
     * @param page             the zero based page.
     * @param size             the page size, at most {@value OperativeApiController#MAX_PAGE_SIZE}.
     * @param authentication   the caller.
     * @return a page of the arbitrations that the caller may see, the newest first.
     */
    @GetMapping
    public ArbitrationPageDto list(
            @RequestParam(defaultValue = "false") final boolean includeConcluded,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toPage(query.search(new ArbitrationFilter(includeConcluded, includeDeleted),
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)),
                callers.from(authentication)));
    }

    /**
     * Tells whether the caller may start an arbitration for a subject, for the buttons of clients.
     *
     * @param type           the type of the subject.
     * @param id             the id of the subject.
     * @param first          one user profile of a challenged blocklist entry.
     * @param second         the other user profile of a challenged blocklist entry.
     * @param authentication the caller.
     * @return whether {@code POST /api/arbitration} would accept the subject from the caller.
     */
    @GetMapping("/may-start")
    public ArbitrationMayStartDto mayStart(
            @RequestParam final ArbitrationSubjectType type,
            @RequestParam final UUID id,
            @RequestParam(required = false) final UUID first,
            @RequestParam(required = false) final UUID second,
            final Authentication authentication) {
        return new ArbitrationMayStartDto(
                query.mayStart(new ArbitrationSubject(type, id, first, second), callers.from(authentication)));
    }

    /**
     * @param id             the arbitration id.
     * @param includeDeleted whether a deleted arbitration is returned too; {@code ADMIN}, {@code JUDGE}, and
     *                       {@code ORGA} only.
     * @param authentication the caller.
     * @return the arbitration.
     */
    @GetMapping(BY_ID)
    public ArbitrationDetailDto get(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            final Authentication authentication) {
        return mapper.toDetail(require(id, includeDeleted, callers.from(authentication)));
    }

    /**
     * Starts an arbitration. The involvement of the caller in the subject decides the roles of the parties.
     *
     * @param body           name, subject, claim, and history entry.
     * @param authentication the caller: a user involved in the subject, or {@code ORGA}.
     * @return the created arbitration with its location.
     */
    @PostMapping(consumes = {CONSUMES_JSON, "application/json"})
    public ResponseEntity<ArbitrationDetailDto> create(
            @RequestBody final ArbitrationWriteDto body, final Authentication authentication) {
        Arbitration saved = command.create(mapper.toDraft(body), body.historyEntry(), callers.from(authentication));
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().replaceQuery(null).path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(mapper.toDetail(saved));
    }

    /**
     * Changes name, claim, and parties. The version of the body is the version the caller read; a different stored
     * version answers 409.
     *
     * @param id             the arbitration id.
     * @param body           the new fields.
     * @param authentication the caller: the preceding judge or {@code ADMIN}.
     * @return the changed arbitration.
     */
    @PutMapping(value = BY_ID, consumes = {CONSUMES_JSON, "application/json"})
    public ArbitrationDetailDto update(
            @PathVariable final UUID id,
            @RequestBody final ArbitrationWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        Arbitration stored = require(id, false, caller);
        return mapper.toDetail(command.update(id, mapper.apply(body, stored), body.historyEntry(), caller));
    }

    /**
     * Records the judgment; the arbitration is concluded afterwards.
     *
     * @param id             the arbitration id.
     * @param body           the judgment.
     * @param authentication the caller: the preceding judge or {@code ADMIN}.
     * @return the concluded arbitration.
     */
    @PostMapping(value = BY_ID + "/conclude", consumes = {CONSUMES_JSON, "application/json"})
    public ArbitrationDetailDto conclude(
            @PathVariable final UUID id,
            @RequestBody final ArbitrationConcludeDto body,
            final Authentication authentication) {
        return mapper.toDetail(command.conclude(id, body.judgment(), body.version(), body.historyEntry(),
                callers.from(authentication)));
    }

    /**
     * Deletes an arbitration (soft delete). A missing or deleted arbitration answers 204 as well, without a change.
     *
     * @param id             the arbitration id.
     * @param authentication the caller: {@code ADMIN}.
     * @return no content.
     */
    @DeleteMapping(BY_ID)
    public ResponseEntity<Void> delete(@PathVariable final UUID id, final Authentication authentication) {
        command.delete(id, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param id             the arbitration id.
     * @param authentication the caller: the preceding judge or {@code ADMIN}.
     * @return the active arbitration; an active arbitration stays unchanged.
     */
    @PostMapping(BY_ID + "/restore")
    public ArbitrationDetailDto restore(@PathVariable final UUID id, final Authentication authentication) {
        return mapper.toDetail(command.restore(id, callers.from(authentication)));
    }

    /**
     * Makes a judge the preceding judge by hand.
     *
     * @param id             the arbitration id.
     * @param body           the judge and the version the caller read.
     * @param authentication the caller: {@code ADMIN}.
     * @return the changed arbitration.
     */
    @PutMapping(value = BY_ID + "/judge", consumes = {CONSUMES_JSON, "application/json"})
    public ArbitrationDetailDto assignJudge(
            @PathVariable final UUID id,
            @RequestBody final ArbitrationJudgeWriteDto body,
            final Authentication authentication) {
        return mapper.toDetail(command.assignJudge(id, body.judge(), body.version(), callers.from(authentication)));
    }

    /**
     * Adds a pair of parties to the arbitration-blocklist; a listed pair stays.
     *
     * @param id             the arbitration id.
     * @param body           the pair.
     * @param authentication the caller: {@code JUDGE} or {@code ADMIN}.
     * @return the changed arbitration.
     */
    @PostMapping(value = BY_ID + "/blocklist", consumes = {CONSUMES_JSON, "application/json"})
    public ArbitrationDetailDto addBlock(
            @PathVariable final UUID id,
            @RequestBody final ArbitrationBlockWriteDto body,
            final Authentication authentication) {
        return mapper.toDetail(command.addBlock(id, body.first(), body.second(), callers.from(authentication)));
    }

    /**
     * Removes a pair from the arbitration-blocklist; a pair that is not listed changes nothing.
     *
     * @param id             the arbitration id.
     * @param first          one user profile of the pair.
     * @param second         the other user profile of the pair.
     * @param authentication the caller: {@code JUDGE} or {@code ADMIN}.
     * @return the changed arbitration.
     */
    @DeleteMapping(BY_ID + "/blocklist")
    public ArbitrationDetailDto removeBlock(
            @PathVariable final UUID id,
            @RequestParam final UUID first,
            @RequestParam final UUID second,
            final Authentication authentication) {
        return mapper.toDetail(command.removeBlock(id, first, second, callers.from(authentication)));
    }

    private Arbitration require(final UUID id, final boolean includeDeleted, final OperativeCaller caller) {
        return query.findById(id, includeDeleted, caller).orElseThrow(() -> new ArbitrationNotFoundException(id));
    }
}
