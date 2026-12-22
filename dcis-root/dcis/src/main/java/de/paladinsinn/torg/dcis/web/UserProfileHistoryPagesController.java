/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

/**
 * The history fragment of a user profile (ADR-053), owner type {@code USER_PROFILE}: loaded by the History tab of the
 * details page and by the History modal of the edit page. Whoever sees the profile reads its public entries; the owner
 * also reads its private entries. Adding an entry needs a login and a role that may add the type.
 */
@Controller
@RequiredArgsConstructor
public class UserProfileHistoryPagesController {
    private static final String PATH = UserProfilePagesController.BY_ID + "/history";
    private static final String VIEW = "dcis/fragments/history";

    private final UserProfileQuery profiles;
    private final HistoryQuery query;
    private final HistoryCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the id of the profile.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(PATH)
    public String history(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        render(request, model, HiddenProfiles.visible(profiles, id, caller), caller, OperativeHistoryPagesController.type(type),
                includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * Adds a manual entry and answers with the refreshed fragment.
     *
     * @param id             the id of the profile.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; HTMX only shows successful answers, so errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment, with the errors if the entry is invalid.
     */
    @PostMapping(PATH)
    public String add(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(profiles, id, caller);
        try {
            command.add(UserProfileQuery.historyOwner(profile, caller), OperativeHistoryPagesController.type(type),
                    data, caller);
            render(request, model, profile, caller, null, false, 1, null, List.of());
        } catch (InvalidOperativeException invalid) {
            if (htmx == null) {
                response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            }
            render(request, model, profile, caller, null, false, 1, data, invalid.violationCodes().stream()
                    .map(violation -> ViolationMessages.message(violation, t)).toList());
        }
        return VIEW;
    }

    private void render(
            final HttpServletRequest request,
            final Model model,
            final UserProfile profile,
            final OperativeCaller caller,
            final HistoryType filter,
            final boolean includeDeleted,
            final int page,
            final String data,
            final List<String> errors) {
        // The owner reads the private entries only after the immutable identity matched the profile (ADR-056).
        var entries = query.history(UserProfileQuery.historyOwner(profile, caller), filter, includeDeleted,
                new PageRequest(Math.max(page, 1) - 1, OperativeHistoryPagesController.PAGE_SIZE), caller);
        String url = request.getContextPath() + UserProfileViewMapper.LIST + "/" + profile.getId() + "/history";
        model.addAttribute("view", views.history(request, url, caller, filter, includeDeleted, entries,
                query.allowedTypes(caller), data, errors));
    }
}
