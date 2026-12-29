/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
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

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The history fragment of an operative (ADR-053): loaded by the History tab of the details page and by the History
 * modal of the edit page. Reading is public, adding an entry needs a login (security chain) and a role that may add
 * the type (history service); a frozen operative takes entries of ADMIN, JUDGE, and ORGA only (ADR-041). The operative
 * decides the faction; a request that names another faction gets 404.
 */
@Controller
@RequiredArgsConstructor
public class OperativeHistoryPagesController {
    /** History entries per page of the fragment without a choice of the reader (ADR-054). */
    public static final int PAGE_SIZE = PageSize.HISTORY.limit();
    private static final String HISTORY = Frame.OPERATIVES + "/{id:[0-9a-fA-F-]{36}}/history";
    private static final String VIEW = HistoryView.VIEW;

    private final OperativeQuery operatives;
    private final HistoryQuery query;
    private final OperativeCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(HISTORY)
    public String history(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        Operative operative = require(id, faction);
        OperativeCaller caller = callers.from(authentication);
        HistoryType filter = type(type);
        render(request, model, operative, caller, filter, includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * Adds a manual entry and answers with the refreshed fragment.
     *
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; HTMX only shows successful answers, so errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment, with the errors if the entry is invalid.
     */
    @PostMapping(HISTORY)
    public String add(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        Operative operative = require(id, faction);
        OperativeCaller caller = callers.from(authentication);
        try {
            command.addHistory(operative, type(type), data, caller);
            render(request, model, operative, caller, null, false, 1, null, List.of());
        } catch (InvalidOperativeException invalid) {
            if (htmx == null) {
                response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            }
            render(request, model, operative, caller, null, false, 1, data, HistoryErrors.of(invalid.violationCodes(), t));
        }
        return VIEW;
    }

    private void render(
            final HttpServletRequest request,
            final Model model,
            final Operative operative,
            final OperativeCaller caller,
            final HistoryType filter,
            final boolean includeDeleted,
            final int page,
            final String data,
            final List<HistoryForm.Error> errors) {
        HistoryOwner owner = HistoryOwner.of(operative);
        var entries = query.history(owner, filter, includeDeleted, PageSizes.pageRequest(request, page, PageSize.HISTORY),
                caller);
        model.addAttribute("view", views.history(request, operative, caller, filter, includeDeleted, entries,
                query.allowedTypes(caller), data, errors));
    }

    private Operative require(final UUID id, final String faction) {
        return operatives.findByIdForRequest(id, faction)
                .orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }

    /**
     * The UI only offers known types; anything else shows all types (filter) or is reported as missing (form).
     *
     * @param slug the slug of the type.
     * @return the type; {@code null} for an unknown slug.
     */
    static HistoryType type(final String slug) {
        return Arrays.stream(HistoryType.values()).filter(type -> type.getSlug().equals(slug)).findFirst()
                .orElse(null);
    }
}
