/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.NewsConsentApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The consent of the handler to the naming of an operative in Core Earth News as a sub-resource of the operative
 * (ADR-006, ADR-008, ADR-041). Thin controller: the use cases decide who grants and withdraws it.
 */
@RestController
@RequestMapping(
        value = "/api/operative/{id}/news-consent",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class NewsConsentApiController {
    private final OperativeQuery operatives;
    private final NewsConsentQuery query;
    private final NewsConsentCommand command;
    private final NewsConsentApiMapper mapper;
    private final OperativeCallerFactory callers;
    private final MessageLocalizer t;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the owner, ORGA, JUDGE, or ADMIN.
     * @return the consent and the present declaration in the language of the request.
     */
    @GetMapping
    public NewsConsentDto get(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication) {
        Operative operative = require(id, faction);
        OperativeCaller caller = callers.from(authentication);
        if (!OperativeVisibility.canSeeNewsConsent(operative, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return mapper.toConsent(operative, query.presentDeclaration(t.locale().getLanguage()));
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param body           the confirmed declaration.
     * @param authentication the owner of the operative.
     * @return no content.
     */
    @PutMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public ResponseEntity<Void> grant(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestBody final NewsConsentWriteDto body,
            final Authentication authentication) {
        command.grant(require(id, faction).getFaction(), id,
                new NewsConsentGrant(body.declaration(), body.language(), body.confirmed()), callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param id                 the operative id.
     * @param faction            the faction named by the request, if any; it must be the faction of the operative.
     * @param requestedByHandler whether the handler requested it; an admin who is not the handler has to confirm this.
     * @param authentication     the owner of the operative or ADMIN.
     * @return no content.
     */
    @DeleteMapping
    public ResponseEntity<Void> withdraw(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean requestedByHandler,
            final Authentication authentication) {
        command.withdraw(require(id, faction).getFaction(), id, requestedByHandler, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    private Operative require(final UUID id, final String faction) {
        return operatives.findByIdForRequest(id, faction)
                .orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }
}
