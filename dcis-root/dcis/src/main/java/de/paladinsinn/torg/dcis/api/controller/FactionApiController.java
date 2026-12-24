/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionPageDto;
import de.paladinsinn.torg.dcis.api.dto.FactionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.FactionWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.Map;
import java.util.UUID;

/**
 * The factions as REST resource (ADR-006, ADR-008, ADR-043). One faction is addressed by its UUID or by its slug on the
 * same path {@code /api/faction/{id}}. Each verb has two methods, and the regular expressions of their path variables
 * tell them apart: {@link FactionSlug#UUID_PATTERN} takes a UUID, {@link FactionSlug#PATTERN} takes a slug, and no
 * value matches both. A reserved slug, such as {@code new}, matches neither and answers 404. No code inspects the
 * value. Reading is public; creating, changing, and deleting is reserved to {@code ORGA} and {@code ADMIN}. Thin
 * controller: HTTP mapping only, every decision is made by the use cases.
 */
@RestController
@RequestMapping(
        value = FactionApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
public class FactionApiController {
    /** The path of the faction resource. */
    public static final String BASE = "/api/faction";
    /** The path variable that takes a UUID. */
    static final String BY_ID = "/{id:" + FactionSlug.UUID_PATTERN + "}";
    /** The path variable that takes a slug. */
    static final String BY_SLUG = "/{slug:" + FactionSlug.PATTERN + "}";
    /** The largest page the API delivers. */
    static final int MAX_PAGE_SIZE = 100;

    private final FactionQuery query;
    private final FactionCommand command;
    private final FactionApiMapper mapper;
    private final OperativeCallerFactory callers;
    private final MessageLocalizer t;
    /** The XP balances of the factions (ADR-062); {@code null} leaves the balances out. */
    private final FactionXpQuery xp;

    /**
     * Without the XP balances: the faction representations carry no balance.
     *
     * @param query   the faction queries.
     * @param command the faction changes.
     * @param mapper  the mapper of the DTOs.
     * @param callers the factory of the use-case callers.
     * @param t       the localizer.
     */
    // Explicit constructor: it keeps the signature from before the XP balances (ADR-062).
    public FactionApiController(final FactionQuery query, final FactionCommand command, final FactionApiMapper mapper,
                                final OperativeCallerFactory callers, final MessageLocalizer t) {
        this(query, command, mapper, callers, t, null);
    }

    /**
     * @param query   the faction queries.
     * @param command the faction changes.
     * @param mapper  the mapper of the DTOs.
     * @param callers the factory of the use-case callers.
     * @param t       the localizer.
     * @param xp      the XP balances of the factions; {@code null} leaves the balances out.
     */
    // Explicit constructor: Spring uses it; the XP query is optional for the constructor above.
    @Autowired
    public FactionApiController(final FactionQuery query, final FactionCommand command, final FactionApiMapper mapper,
                                final OperativeCallerFactory callers, final MessageLocalizer t,
                                final FactionXpQuery xp) {
        this.query = query;
        this.command = command;
        this.mapper = mapper;
        this.callers = callers;
        this.t = t;
        this.xp = xp;
    }

    /**
     * @param page the zero based page.
     * @param size the page size, at most {@value #MAX_PAGE_SIZE}.
     * @return a page of the factions that are not deleted, ordered by slug.
     */
    @GetMapping
    public FactionPageDto list(
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size) {
        FactionPageDto found = mapper.toPage(query.list(new PageRequest(page, Math.min(size, MAX_PAGE_SIZE))), t);
        if (xp == null) {
            return found;
        }
        Map<String, FactionXp> balances = xp.balances();
        return new FactionPageDto(found.content().stream()
                .map(summary -> new FactionSummaryDto(summary.slug(), summary.name(), summary.cosm(),
                        balance(balances, summary.slug()))).toList(),
                found.page(), found.size(), found.totalElements(), found.totalPages());
    }

    /**
     * @param id             the id of the faction.
     * @param authentication the caller, if any; only ORGA and ADMIN see the source URLs of the images (ADR-042).
     * @return the faction.
     */
    @GetMapping(BY_ID)
    public FactionDetailDto get(@PathVariable final UUID id, final Authentication authentication) {
        return withXp(mapper.toDetail(query.findById(id).orElseThrow(() -> new FactionNotFoundException(id)), t,
                callers.from(authentication).isPrivileged()));
    }

    /**
     * @param slug           the slug of the faction.
     * @param authentication the caller, if any; only ORGA and ADMIN see the source URLs of the images (ADR-042).
     * @return the faction.
     */
    @GetMapping(BY_SLUG)
    public FactionDetailDto getBySlug(@PathVariable final String slug, final Authentication authentication) {
        return withXp(mapper.toDetail(query.findBySlug(slug).orElseThrow(() -> new FactionNotFoundException(slug)),
                t, callers.from(authentication).isPrivileged()));
    }

    /**
     * @param body           slug, name, description, cosm, system name, and the text of the history entry of the new faction.
     * @param authentication the caller.
     * @return the created faction with its location {@code /api/faction/<slug>}.
     */
    @PostMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public ResponseEntity<FactionDetailDto> create(
            @RequestBody final FactionWriteDto body,
            final Authentication authentication) {
        Faction saved = command.create(mapper.toFaction(body), body.historyEntry(), callers.from(authentication));
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{slug}")
                .buildAndExpand(saved.getSlug()).toUri();
        return ResponseEntity.created(location).body(withXp(mapper.toDetail(saved, t)));
    }

    /**
     * Changes name, description, and system name; a slug or cosm in the body is ignored.
     *
     * @param id             the id of the faction.
     * @param body           the new name, description, system name, and the text of the history entry.
     * @param authentication the caller.
     * @return the changed faction.
     */
    @PutMapping(value = BY_ID, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public FactionDetailDto update(
            @PathVariable final UUID id,
            @RequestBody final FactionWriteDto body,
            final Authentication authentication) {
        return withXp(mapper.toDetail(command.update(id, body.name(), body.description(), body.systemName(),
                body.historyEntry(), callers.from(authentication)), t));
    }

    /**
     * Changes name, description, and system name; a slug or cosm in the body is ignored.
     *
     * @param slug           the slug of the faction.
     * @param body           the new name, description, system name, and the text of the history entry.
     * @param authentication the caller.
     * @return the changed faction.
     */
    @PutMapping(value = BY_SLUG, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public FactionDetailDto updateBySlug(
            @PathVariable final String slug,
            @RequestBody final FactionWriteDto body,
            final Authentication authentication) {
        return withXp(mapper.toDetail(command.updateBySlug(slug, body.name(), body.description(), body.systemName(),
                body.historyEntry(), callers.from(authentication)), t));
    }

    /**
     * Deletes the faction (soft delete); its slug stays taken.
     *
     * @param id             the id of the faction.
     * @param authentication the caller.
     * @return no content.
     */
    @DeleteMapping(BY_ID)
    public ResponseEntity<Void> delete(@PathVariable final UUID id, final Authentication authentication) {
        command.delete(id, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * Deletes the faction (soft delete); its slug stays taken.
     *
     * @param slug           the slug of the faction.
     * @param authentication the caller.
     * @return no content.
     */
    @DeleteMapping(BY_SLUG)
    public ResponseEntity<Void> deleteBySlug(@PathVariable final String slug, final Authentication authentication) {
        command.deleteBySlug(slug, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /** The detail with the XP balance of the faction, if the balances are wired. */
    private FactionDetailDto withXp(final FactionDetailDto detail) {
        return xp == null ? detail : new FactionDetailDto(detail.id(), detail.slug(), detail.name(),
                detail.description(), detail.cosm(), detail.cosmId(), detail.systemName(), detail.created(),
                detail.modified(), detail.logo(), detail.favicon(), detail.symbol(),
                balance(xp.balances(), detail.slug()));
    }

    /** The balance of a faction; a faction without a booking has {@code 0}. */
    private static Integer balance(final Map<String, FactionXp> balances, final String slug) {
        FactionXp account = balances.get(slug);
        return account == null ? 0 : account.getBalance();
    }
}
