/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

/**
 * The briefings and reports of an operative (the Briefings tab of the operative page) and of a commander (the page of
 * the commander), both as tiles sorted by date. The use cases decide what the reader sees; both pages need a login.
 */
@Controller
@RequiredArgsConstructor
public class ActivityPagesController {
    private static final String FRAGMENT = "dcis/fragments/activityResults";
    private static final String OPERATIVE = Frame.OPERATIVES + "/{id:" + PageSupport.UUID_PATTERN + "}/briefings";
    private static final String COMMANDER = Frame.COMMANDER;
    private static final String COMMANDER_PAGE = COMMANDER + "/{id:" + PageSupport.UUID_PATTERN + "}";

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
     * @param authentication the user.
     * @param request        the request.
     * @return a redirect to the page of the signed in user as commander, which the id of the user profile names.
     * @throws OperativeAccessDeniedException if the user has no user profile.
     */
    @GetMapping({COMMANDER, COMMANDER + "/"})
    public String own(final Authentication authentication, final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        if (caller.profileId() == null) {
            // The page of a commander is the page of a user profile (ADR-056); without one there is none.
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        return PageSupport.redirect(request, COMMANDER + "/" + caller.profileId());
    }

    /**
     * @param id             the id of the user profile of the commander.
     * @param includeDeleted whether the own deleted briefings and reports are listed; managers list all of them.
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the tiles.
     * @param authentication the user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the page of the commander or, for HTMX, the fragment with the tiles.
     * @throws UserProfileNotFoundException if there is no user profile of the id.
     */
    @GetMapping(COMMANDER_PAGE)
    public String ofCommander(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        var found = activities.activitiesOfCommander(faction, id, includeDeleted,
                PageSupport.pageRequest(page, BriefingViewMapper.PAGE_SIZE), caller);
        Frame frame = views.frame(request, caller, faction);
        var list = mapper.activities(frame, frame.commanderUrl(id), found, includeDeleted, true);
        response.addHeader(HttpHeaders.VARY, "HX-Request");
        if (htmx != null) {
            model.addAttribute("view", list);
            return FRAGMENT;
        }
        String name = activities.commanderName(id, caller).orElseThrow(() -> new UserProfileNotFoundException(id));
        model.addAttribute("view", mapper.commander(frame, id, name, caller, list));
        return "dcis/pages/commander";
    }
}
