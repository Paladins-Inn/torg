/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.CosmDto;
import de.paladinsinn.torg.dcis.api.dto.FactionDto;
import de.paladinsinn.torg.dcis.support.Factions;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The factions of the table {@code dcis_faction} and the cosms of the table {@code dcis_cosm} (ADR-043) that somebody can
 * choose, with their display names in the language of the request. Both lists are public and outside the tenant.
 */
@RestController
@RequestMapping(
        value = "/api",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class CatalogReferenceApiController {
    private final Factions factions;
    private final MessageLocalizer t;

    /**
     * @return all factions (tenants) that are not deleted.
     */
    @GetMapping("/factions")
    public List<FactionDto> factions() {
        return factions.choices(List.of()).stream().map(slug -> new FactionDto(slug, t.label("faction", slug))).toList();
    }

    /**
     * @return all cosms.
     */
    @GetMapping("/cosms")
    public List<CosmDto> cosms() {
        return factions.cosms().stream().map(slug -> new CosmDto(slug, factions.cosmLabel(t, slug))).toList();
    }
}
