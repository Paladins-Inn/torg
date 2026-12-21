/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.controller;

import de.paladinsinn.torg.codex.api.configuration.OptionalDriveThruApiKey;
import de.paladinsinn.torg.codex.api.dto.PublicationDetailDto;
import de.paladinsinn.torg.codex.api.dto.PublicationSummaryDto;
import de.paladinsinn.torg.codex.api.mapper.PublicationMapper;
import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.domain.model.Publication;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@OptionalDriveThruApiKey
@RestController
@RequestMapping("/api/publications")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicationController {
    private final CatalogQuery<Publication> catalogQuery;
    private final PublicationMapper mapper;
    @GetMapping
    public List<PublicationSummaryDto> list() {
        return catalogQuery.findAll().stream().map(mapper::toSummary).toList();
    }
    @GetMapping("/{id}")
    public ResponseEntity<PublicationDetailDto> getById(@PathVariable UUID id) {
        return catalogQuery.findById(id)
                .map(mapper::toDetail)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
