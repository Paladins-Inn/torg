/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.CampaignDto;
import de.paladinsinn.torg.dcis.api.dto.CampaignWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.CampaignApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.CampaignCommand;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The campaign as REST resource (ADR-006, ADR-062). Everybody reads it, {@code ORGA} and {@code ADMIN} change it. There is
 * exactly one campaign, so the path names none, and no operation creates or deletes it.
 */
@RestController
@RequestMapping(
        value = CampaignApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class CampaignApiController {
    /** The path of the resource. */
    public static final String BASE = "/api/campaign";
    private final CampaignQuery query;
    private final CampaignCommand command;
    private final CampaignApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @return the campaign.
     */
    @GetMapping
    public CampaignDto get() {
        return mapper.toDto(query.current().orElseThrow(CampaignNotFoundException::new));
    }

    /**
     * @param body           the new values.
     * @param authentication the caller.
     * @return the changed campaign.
     */
    @PutMapping(consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public CampaignDto update(@RequestBody final CampaignWriteDto body, final Authentication authentication) {
        return mapper.toDto(command.update(mapper.toCampaign(body), body.historyEntry(), callers.from(authentication)));
    }
}
