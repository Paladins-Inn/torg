/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.FactionXpDto;
import de.paladinsinn.torg.dcis.api.dto.FactionXpWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.DecisionPointApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The XP account of a faction as REST resource (ADR-006, ADR-062): {@code /api/faction/<slug>/xp}. Everybody reads the
 * balance; {@code JUDGE}, {@code ORGA}, and {@code ADMIN} set it directly, with the balance they read and a history
 * entry of the faction. Thin controller: the use cases decide.
 */
@RestController
@RequestMapping(
        value = FactionXpApiController.PATH,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class FactionXpApiController {
    /** The path of the XP account of one faction. */
    public static final String PATH = FactionApiController.BASE + "/{slug:" + FactionSlug.PATTERN + "}/xp";

    private final FactionXpQuery query;
    private final FactionXpCommand command;
    private final DecisionPointApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param slug the slug of the faction.
     * @return the XP account of the faction.
     */
    @GetMapping
    public FactionXpDto get(@PathVariable final String slug) {
        return mapper.toXp(query.balance(slug));
    }

    /**
     * @param slug           the slug of the faction.
     * @param body           the new balance, the balance that the caller read, and the text of the history entry.
     * @param authentication the caller; {@code JUDGE}, {@code ORGA}, or {@code ADMIN}.
     * @return the changed XP account.
     */
    @PutMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public FactionXpDto change(
            @PathVariable final String slug,
            @RequestBody final FactionXpWriteDto body,
            final Authentication authentication) {
        if (body.balance() == null) {
            throw new InvalidDecisionPointException(List.of(Violation.of("balance", Violation.REQUIRED)));
        }
        return mapper.toXp(command.change(slug, body.balance(), body.expectedBalance(), body.historyEntry(),
                callers.from(authentication)));
    }
}
