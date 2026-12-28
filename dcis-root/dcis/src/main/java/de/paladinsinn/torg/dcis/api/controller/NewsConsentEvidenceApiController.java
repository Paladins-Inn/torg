/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.NewsConsentEvidencePageDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentRepetitionDto;
import de.paladinsinn.torg.dcis.api.mapper.NewsConsentApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceQuery;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The evidences of the consents to the naming of operatives in Core Earth News as REST resource (ADR-006, ADR-041). The
 * use cases let only ADMIN read them and hold their deletion.
 */
@RestController
@RequestMapping(
        value = "/api/news-consent-evidence",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class NewsConsentEvidenceApiController {
    private static final String HOLD = "/{id}/hold";

    private final NewsConsentEvidenceQuery query;
    private final NewsConsentEvidenceCommand command;
    private final NewsConsentRepeatCommand repeats;
    private final NewsConsentApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param operative      the id of the operative; {@code null} for every operative.
     * @param profile        the id of the user profile that consented; {@code null} for every profile.
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication an admin.
     * @return a page of the evidences, the latest consent first.
     */
    @GetMapping
    public NewsConsentEvidencePageDto list(
            @RequestParam(required = false) final UUID operative,
            @RequestParam(required = false) final UUID profile,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toPage(query.find(new NewsConsentEvidenceFilter(operative, profile),
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)),
                callers.from(authentication)));
    }

    /**
     * Lets the DCIS send the events of all consents again.
     *
     * @param authentication an admin.
     * @return the number of operatives with a consent.
     */
    @PostMapping("/repetition")
    public NewsConsentRepetitionDto repeat(final Authentication authentication) {
        return new NewsConsentRepetitionDto(repeats.repeatAll(callers.from(authentication)));
    }

    /**
     * @param id             the id of the evidence.
     * @param authentication an admin.
     * @return no content: the deletion is held.
     */
    @PutMapping(HOLD)
    public ResponseEntity<Void> hold(@PathVariable final UUID id, final Authentication authentication) {
        command.setHold(id, true, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param id             the id of the evidence.
     * @param authentication an admin.
     * @return no content: the hold is lifted.
     */
    @DeleteMapping(HOLD)
    public ResponseEntity<Void> release(@PathVariable final UUID id, final Authentication authentication) {
        command.setHold(id, false, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }
}
