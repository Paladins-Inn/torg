/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.controller;

import de.paladinsinn.torg.codex.api.configuration.OptionalDriveThruApiKey;
import de.paladinsinn.torg.codex.api.dto.PowerListSummaryDto;
import de.paladinsinn.torg.codex.api.mapper.PowerListMapper;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@OptionalDriveThruApiKey
@RestController
@RequestMapping("/api/power-lists")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PowerListController {
    private final RestrictedCatalogQuery<PowerList> catalogQuery;
    private final PowerListMapper mapper;
    private final CurrentUserCensorFactory censorFactory;
    private final CatalogAccessResponses responses;
    @GetMapping
    public List<PowerListSummaryDto> list(@RequestParam(required = false) String cosm) {
        final var results = cosm != null ? catalogQuery.findByCosm(cosm) : catalogQuery.findAll();
        return results.stream().map(mapper::toSummary).toList();
    }
    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable UUID id) {
        final Censor censor = censorFactory.create();
        return responses.toResponse(catalogQuery.findById(id), e -> mapper.toDetail(e, censor));
    }
}
