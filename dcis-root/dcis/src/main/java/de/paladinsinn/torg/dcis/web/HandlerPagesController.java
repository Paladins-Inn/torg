/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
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
 * The operatives a user profile controls (the Handler tab of the user profile) as the tiles of the operative list. The
 * operatives are tenant data (ADR-043): only those of the selected faction are listed; retired ones are not.
 */
@Controller
@RequiredArgsConstructor
public class HandlerPagesController {
    private static final String FRAGMENT = "dcis/fragments/handlerOperatives";
    private static final String HANDLER = Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}/operatives";

    private final UserProfileQuery profiles;
    private final OperativeQuery operatives;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param id             the id of the user profile of the handler.
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the tiles, loaded into the Handler tab of the user profile.
     * @throws UserProfileNotFoundException if the viewer cannot see a user profile of the id.
     */
    @GetMapping(HANDLER)
    public String ofHandler(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        HiddenProfiles.visible(profiles, id, caller);
        String faction = selection.current(request);
        var found = operatives.findByOwner(faction, id, PageSupport.pageRequest(page, DcisViewMapper.PAGE_SIZE));
        Frame frame = views.frame(request, caller, faction);
        model.addAttribute("view", views.handlerOperatives(frame, frame.profileOperativesUrl(id), found));
        return FRAGMENT;
    }
}
