/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.PersonnelFilePageDto;
import de.paladinsinn.torg.dcis.api.mapper.PersonnelFileApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The personnel file of an operative as sub-resource of the operative (ADR-006, ADR-008, ADR-043): its missions and
 * reports in one list, newest first. The operative decides the faction; a request that names another faction gets 404.
 * Deleted entries follow ADR-007. Thin controller: the use case decides.
 */
@RestController
@RequestMapping(
        value = "/api/operative/{id}/missions",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class OperativePersonnelFileApiController {
    private final OperativeQuery query;
    private final PersonnelFileApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param type           {@code missions} or {@code reports} for one kind only; absent for both.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the zero based page.
     * @param size           the page size.
     * @param authentication the caller, if any.
     * @return a page of the personnel file.
     */
    @GetMapping
    public PersonnelFilePageDto personnelFile(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toPage(query.personnelFile(id, faction, mapper.toKind(type), includeDeleted,
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)),
                callers.from(authentication)));
    }
}
