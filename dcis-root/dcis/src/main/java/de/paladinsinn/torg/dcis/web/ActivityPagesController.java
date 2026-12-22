/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

/**
 * The briefings and reports of an operative (the Briefings tab of the operative page) and of a commander (the Missions
 * and the Reports tab of the user profile), as tiles sorted by date. The use cases decide what the reader sees; all
 * need a login. The briefings and reports of a commander that the reader may not read answer 404.
 */
@Controller
@RequiredArgsConstructor
public class ActivityPagesController {
    private static final String FRAGMENT = "dcis/fragments/activityResults";
    private static final String OPERATIVE = Frame.OPERATIVES + "/{id:" + PageSupport.UUID_PATTERN + "}/briefings";
    private static final String COMMANDER_BRIEFINGS =
            Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}/briefings";
    private static final String COMMANDER_REPORTS =
            Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}/reports";

    private final ActivityQuery activities;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final BriefingViewMapper mapper;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param includeDeleted whether deleted briefings and reports are listed; ORGA, JUDGE, and ADMIN only.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the tiles, loaded into the Briefings tab.
     */
    @GetMapping(OPERATIVE)
    public String ofOperative(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        var found = activities.activitiesOfOperative(id, faction, includeDeleted,
                PageSupport.pageRequest(page, BriefingViewMapper.PAGE_SIZE), caller);
        Frame frame = views.frame(request, caller, selection.current(request));
        model.addAttribute("view", mapper.activities(frame, frame.operativeUrl(id) + "/briefings", found,
                includeDeleted, DeletedEntries.mayInclude(caller)));
        return FRAGMENT;
    }

    /**
     * @param id             the id of the user profile of the commander.
     * @param includeDeleted whether the own deleted briefings are listed; managers list all of them.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the briefings, loaded into the Missions tab of the user profile.
     * @throws UserProfileNotFoundException if there is no user profile of the id, or the viewer may not read its
     *                                      briefings.
     */
    @GetMapping(COMMANDER_BRIEFINGS)
    public String ofCommanderBriefings(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        // A commander the viewer may not read looks like an unknown profile (404), not like a forbidden one.
        var found = HiddenProfiles.visible(id, caller, () -> activities.briefingsOfCommander(faction, id,
                includeDeleted, PageSupport.pageRequest(page, BriefingViewMapper.PAGE_SIZE), caller));
        Frame frame = views.frame(request, caller, faction);
        HiddenProfiles.visible(id, caller, () -> activities.commanderName(id, caller))
                .orElseThrow(() -> new UserProfileNotFoundException(id));
        model.addAttribute("view", mapper.activities(frame, frame.profileBriefingsUrl(id), "dcis-commander-briefings",
                found, includeDeleted, true));
        return FRAGMENT;
    }

    /**
     * @param id             the id of the user profile of the commander.
     * @param includeDeleted whether the own deleted reports are listed; managers list all of them.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the reports, loaded into the Reports tab of the user profile.
     * @throws UserProfileNotFoundException if there is no user profile of the id, or the viewer may not read its
     *                                      reports.
     */
    @GetMapping(COMMANDER_REPORTS)
    public String ofCommanderReports(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        var found = HiddenProfiles.visible(id, caller, () -> activities.reportsOfCommander(faction, id,
                includeDeleted, PageSupport.pageRequest(page, BriefingViewMapper.PAGE_SIZE), caller));
        Frame frame = views.frame(request, caller, faction);
        HiddenProfiles.visible(id, caller, () -> activities.commanderName(id, caller))
                .orElseThrow(() -> new UserProfileNotFoundException(id));
        model.addAttribute("view", mapper.activities(frame, frame.profileReportsUrl(id), "dcis-commander-reports",
                found, includeDeleted, true));
        return FRAGMENT;
    }
}
