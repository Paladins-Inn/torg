/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.BriefingPageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.ReportPageDto;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileActivityApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The operatives, briefings, and reports of a user profile as read-only sub-resources of the profile (ADR-006,
 * ADR-008, ADR-056). The faction (tenant) is the query parameter {@code faction} (default faction if absent), like for
 * the operatives. Thin controller: HTTP mapping only; the use cases decide what the caller sees. They stay endpoints of
 * the DCIS below the shared REST contract of the profiles of torg-security (ADR-064).
 */
@RestController
@RequestMapping(
        value = UserProfileActivitiesApiController.BASE + "/{id}",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class UserProfileActivitiesApiController {
    /** The path of the profiles; the shared REST contract of torg-security serves the profiles themselves (ADR-064). */
    public static final String BASE = "/api/user-profile";

    private final UserProfileQuery profiles;
    private final OperativeQuery operatives;
    private final ActivityQuery activities;
    private final OperativeApiMapper operativeMapper;
    private final UserProfileActivityApiMapper mapper;
    private final OperativeCallerFactory callers;
    private final Factions factions;
    private final MessageLocalizer t;

    /**
     * @param id             the id of the profile.
     * @param faction        the faction (tenant); {@code null} for the default faction.
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication the caller, if any.
     * @param request        the request.
     * @return a page of the operatives of the profile in the faction, ordered by name.
     */
    @GetMapping("/operatives")
    public OperativePageDto operatives(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        profiles.get(id, caller);
        var result = operatives.findByOwner(factions.resolve(faction), id, pageRequest(page, size));
        return operativeMapper.toPage(result, new ApiContext(t, caller, request.getContextPath(),
                factions.cosmLabels(t)));
    }

    /**
     * @param id             the id of the profile of the commander.
     * @param faction        the faction (tenant); {@code null} for the default faction.
     * @param includeDeleted whether deleted briefings are listed too.
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication the caller.
     * @return a page of the briefings of the commander in the faction, latest date first.
     */
    @GetMapping("/briefings")
    public BriefingPageDto briefings(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        profiles.get(id, caller);
        return mapper.toBriefingPage(activities.briefingsOfCommander(
                factions.resolve(faction), id, includeDeleted, pageRequest(page, size), caller));
    }

    /**
     * @param id             the id of the profile of the commander.
     * @param faction        the faction (tenant); {@code null} for the default faction.
     * @param includeDeleted whether deleted reports are listed too.
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication the caller.
     * @return a page of the reports of the commander in the faction, latest date first.
     */
    @GetMapping("/reports")
    public ReportPageDto reports(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        profiles.get(id, caller);
        return mapper.toReportPage(activities.reportsOfCommander(
                factions.resolve(faction), id, includeDeleted, pageRequest(page, size), caller));
    }

    private static PageRequest pageRequest(final int page, final int size) {
        return new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE));
    }
}
