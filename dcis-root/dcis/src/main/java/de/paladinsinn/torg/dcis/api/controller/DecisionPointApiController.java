/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.DecisionPointDetailDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointEvaluationDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointPageDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointRatingDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointWriteDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeOperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeRowPageDto;
import de.paladinsinn.torg.dcis.api.mapper.DecisionPointApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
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
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/**
 * The decision points of the campaign as REST resource (ADR-006, ADR-007, ADR-008, ADR-062): the same rights as the
 * web UI. Rated decision points that are not deleted are public, with their data, their published missions, their
 * evaluation numbers, and the XP of their factions; {@code ORGA}, {@code JUDGE}, and {@code ADMIN} read everything,
 * the rows and operatives of the evaluation included; {@code ORGA} and {@code ADMIN} create, change, delete, restore,
 * and rate. Thin controller: HTTP mapping only, every decision is made by the use cases.
 */
@RestController
@RequestMapping(
        value = DecisionPointApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class DecisionPointApiController {
    /** The path of the decision point resource. */
    public static final String BASE = "/api/history";
    /** The path of one decision point. */
    static final String BY_ID = "/{id}";

    private final DecisionPointQuery query;
    private final DecisionPointCommand command;
    private final DecisionPointEvaluationQuery evaluation;
    private final DecisionPointApiMapper mapper;
    private final MissionApiMapper missions;
    private final OperativeCallerFactory callers;
    private final Factions factions;
    private final DecisionPointImages images;

    /**
     * @param faction        only the decision points that span this faction; {@code null} for all.
     * @param q              text searched in the name.
     * @param state          only the decision points in this state ({@code open}, {@code due}, {@code rated}).
     * @param includeDeleted whether deleted decision points are listed too (ADR-007).
     * @param page           the zero based page.
     * @param size           the page size, at most {@value OperativeApiController#MAX_PAGE_SIZE}.
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return a page of the decision points that the caller may see, the latest target time first.
     */
    @GetMapping
    public DecisionPointPageDto list(
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String q,
            @RequestParam(required = false) final String state,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication,
            final HttpServletRequest request) {
        DecisionPointFilter filter = new DecisionPointFilter(q == null || q.isBlank() ? null : q,
                faction == null ? null : factions.require(faction),
                state == null ? null : DecisionPointState.fromSlug(state), includeDeleted);
        return mapper.toPage(query.search(filter, pageRequest(page, size), callers.from(authentication)),
                query::state, request.getContextPath());
    }

    /**
     * @param id             the id of the decision point.
     * @param includeDeleted whether a deleted decision point is returned too (ADR-007).
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return the decision point.
     */
    @GetMapping(BY_ID)
    public DecisionPointDetailDto get(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            final Authentication authentication,
            final HttpServletRequest request) {
        return detail(require(id, includeDeleted, callers.from(authentication)), request);
    }

    /**
     * @param body           the fields of the new decision point.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @param request        the request.
     * @return the created decision point with its location.
     */
    @PostMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public ResponseEntity<DecisionPointDetailDto> create(
            @RequestBody final DecisionPointWriteDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        // The id and the version are never chosen by the client.
        DecisionPoint draft = apply(body, query.newDecisionPoint(null)).toBuilder().version(null).build();
        DecisionPoint saved = command.create(draft, body.historyEntry(), callers.from(authentication));
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().replaceQuery(null).path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(detail(saved, request));
    }

    /**
     * @param id             the id of the decision point.
     * @param body           the new fields; the version is the version the caller read.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @param request        the request.
     * @return the changed decision point.
     */
    @PutMapping(value = BY_ID, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public DecisionPointDetailDto update(
            @PathVariable final UUID id,
            @RequestBody final DecisionPointWriteDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        DecisionPoint stored = require(id, false, caller);
        return detail(command.update(id, apply(body, stored), body.historyEntry(), caller), request);
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @return no content; a missing or deleted decision point answers 204 as well.
     */
    @DeleteMapping(BY_ID)
    public ResponseEntity<Void> delete(@PathVariable final UUID id, final Authentication authentication) {
        command.delete(id, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @param request        the request.
     * @return the active decision point.
     */
    @PostMapping(BY_ID + "/restore")
    public DecisionPointDetailDto restore(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        return detail(command.restore(id, callers.from(authentication)), request);
    }

    /**
     * @param id             the id of the decision point.
     * @param body           the XP per faction, the version the caller read, and the text of the history entry.
     * @param authentication the caller; {@code ORGA} or {@code ADMIN}.
     * @param request        the request.
     * @return the rated decision point.
     */
    @PutMapping(value = BY_ID + "/rating", consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public DecisionPointDetailDto rate(
            @PathVariable final UUID id,
            @RequestBody final DecisionPointRatingDto body,
            final Authentication authentication,
            final HttpServletRequest request) {
        return detail(command.rate(id, body.xp(), body.version(), body.historyEntry(), callers.from(authentication)),
                request);
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the caller, if any.
     * @return the evaluation numbers.
     */
    @GetMapping(BY_ID + "/evaluation")
    public DecisionPointEvaluationDto evaluation(@PathVariable final UUID id, final Authentication authentication) {
        return mapper.toEvaluation(evaluation.evaluation(id, callers.from(authentication)));
    }

    /**
     * @param id             the id of the decision point.
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return the missions of the decision point that the caller may see.
     */
    @GetMapping(BY_ID + "/missions")
    public MissionPageDto missions(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication,
            final HttpServletRequest request) {
        return missions.toPage(evaluation.missions(id, pageRequest(page, size), callers.from(authentication)),
                request.getContextPath());
    }

    /**
     * @param id             the id of the decision point.
     * @param outcome        only this result of the debrief or report.
     * @param source         only the rows of this source ({@code mission} or {@code report}).
     * @param target         only the rows of this mission or report.
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication the caller; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return a page of the rows.
     */
    @GetMapping(BY_ID + "/outcomes")
    public OutcomeRowPageDto outcomes(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String outcome,
            @RequestParam(required = false) final String source,
            @RequestParam(required = false) final UUID target,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toRowPage(evaluation.outcomes(id, filter(outcome, source, target), pageRequest(page, size),
                callers.from(authentication)));
    }

    /**
     * @param id             the id of the decision point.
     * @param outcome        only this success level of the operative itself.
     * @param source         only the operatives of rows of this source ({@code mission} or {@code report}).
     * @param target         only the operatives of the rows of this mission or report.
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication the caller; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return a page of the operatives.
     */
    @GetMapping(BY_ID + "/operatives")
    public OutcomeOperativePageDto operatives(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String outcome,
            @RequestParam(required = false) final String source,
            @RequestParam(required = false) final UUID target,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toOperativePage(evaluation.operatives(id, filter(outcome, source, target),
                pageRequest(page, size), callers.from(authentication)));
    }

    /**
     * Applies the submitted fields: name, short description, long text, and image are replaced; earliest start,
     * target, and factions keep their value when absent.
     */
    private DecisionPoint apply(final DecisionPointWriteDto body, final DecisionPoint base) {
        List<Violation> violations = new ArrayList<>();
        DecisionPoint.DecisionPointBuilder builder = base.toBuilder()
                .version(body.version())
                .name(body.name())
                .shortDescription(body.shortDescription())
                .longText(body.longText())
                .ced(body.ced())
                .image(images.choose(body.image(), violations).orElse(null));
        if (!violations.isEmpty()) {
            throw new InvalidDecisionPointException(violations);
        }
        if (body.earliestStart() != null) {
            builder.earliestStart(body.earliestStart().withOffsetSameInstant(ZoneOffset.UTC));
        }
        if (body.target() != null) {
            builder.target(body.target().withOffsetSameInstant(ZoneOffset.UTC));
        }
        if (body.factions() != null) {
            builder.clearFactions().factions(new LinkedHashSet<>(body.factions()));
        }
        return builder.build();
    }

    private static OutcomeFilter filter(final String outcome, final String source, final UUID target) {
        return new OutcomeFilter(outcome == null ? null : OutcomeLevel.fromSlug(outcome),
                source == null ? null : OutcomeSource.fromSlug(source), target);
    }

    private static PageRequest pageRequest(final int page, final int size) {
        return new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE));
    }

    private DecisionPointDetailDto detail(final DecisionPoint point, final HttpServletRequest request) {
        return mapper.toDetail(point, query::state, request.getContextPath());
    }

    private DecisionPoint require(final UUID id, final boolean includeDeleted, final OperativeCaller caller) {
        return query.findById(id, includeDeleted, caller).orElseThrow(() -> new DecisionPointNotFoundException(id));
    }
}
