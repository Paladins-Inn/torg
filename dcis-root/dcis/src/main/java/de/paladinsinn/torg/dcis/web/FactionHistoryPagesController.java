/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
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
 * The history fragment of a faction (ADR-053), owner type {@code FACTION}: loaded by the History tab of the details
 * page and by the History modal of the edit page. Reading is public; adding an entry needs a login (security chain) and
 * a role that may add the type (history service). Like the faction pages, the fragment takes the UUID or the slug.
 */
@Controller
@RequiredArgsConstructor
public class FactionHistoryPagesController {
    private static final String BY_ID = FactionPagesController.BY_ID + "/history";
    private static final String BY_SLUG = FactionPagesController.BY_SLUG + "/history";
    private static final String VIEW = HistoryView.VIEW;

    private final FactionQuery factions;
    private final HistoryQuery query;
    private final HistoryCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the id of the faction.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(BY_ID)
    public String history(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        render(request, model, requireById(id), callers.from(authentication),
                OperativeHistoryPagesController.type(type), includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * @param slug           the slug of the faction.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(BY_SLUG)
    public String historyBySlug(
            @PathVariable final String slug,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        render(request, model, requireBySlug(slug), callers.from(authentication),
                OperativeHistoryPagesController.type(type), includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * Adds a manual entry and answers with the refreshed fragment.
     *
     * @param id             the id of the faction.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; HTMX only shows successful answers, so errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment, with the errors if the entry is invalid.
     */
    @PostMapping(BY_ID)
    public String add(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        add(requireById(id), type, data, htmx, authentication, request, response, model);
        return VIEW;
    }

    /**
     * Adds a manual entry and answers with the refreshed fragment.
     *
     * @param slug           the slug of the faction.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; HTMX only shows successful answers, so errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment, with the errors if the entry is invalid.
     */
    @PostMapping(BY_SLUG)
    public String addBySlug(
            @PathVariable final String slug,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        add(requireBySlug(slug), type, data, htmx, authentication, request, response, model);
        return VIEW;
    }

    private void add(
            final Faction faction,
            final String type,
            final String data,
            final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        try {
            command.add(HistoryOwner.of(faction), OperativeHistoryPagesController.type(type), data, caller);
            render(request, model, faction, caller, null, false, 1, null, List.of());
        } catch (InvalidOperativeException invalid) {
            if (htmx == null) {
                response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            }
            render(request, model, faction, caller, null, false, 1, data, HistoryErrors.of(invalid.violationCodes(), t));
        }
    }

    private void render(
            final HttpServletRequest request,
            final Model model,
            final Faction faction,
            final OperativeCaller caller,
            final HistoryType filter,
            final boolean includeDeleted,
            final int page,
            final String data,
            final List<HistoryForm.Error> errors) {
        var entries = query.history(HistoryOwner.of(faction), filter, includeDeleted,
                new PageRequest(Math.max(page, 1) - 1, OperativeHistoryPagesController.PAGE_SIZE), caller);
        String url = request.getContextPath() + FactionPagesController.LIST_PATH + "/" + faction.getSlug() + "/history";
        model.addAttribute("view", views.history(request, url, caller, filter, includeDeleted, entries,
                query.allowedTypes(caller), data, errors));
    }

    private Faction requireById(final UUID id) {
        return factions.findById(id).orElseThrow(() -> new FactionNotFoundException(id));
    }

    private Faction requireBySlug(final String slug) {
        return factions.findBySlug(slug).orElseThrow(() -> new FactionNotFoundException(slug));
    }
}
