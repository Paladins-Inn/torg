/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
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
 * The history fragment of an arbitration (ADR-053, ADR-060), loaded by the History tab of the detail page and by the
 * History button of the edit form. Whoever may read the arbitration reads its history; the history decides which
 * entries the reader sees.
 */
@Controller
@RequiredArgsConstructor
public class ArbitrationHistoryPagesController {
    private static final String PATH = ArbitrationPagesController.BY_ID + "/history";
    private static final String VIEW = HistoryView.VIEW;

    private final ArbitrationQuery arbitrations;
    private final HistoryQuery query;
    private final HistoryCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the id of the arbitration.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too ({@code ADMIN}, {@code JUDGE}, and {@code ORGA}
     *                       only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the signed in user.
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
        render(request, model, caller, owner(id, caller), id, OperativeHistoryPagesController.type(type),
                includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * @param id             the id of the arbitration.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment.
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
        HistoryOwner owner = owner(id, caller);
        try {
            command.add(owner, OperativeHistoryPagesController.type(type), data, caller);
            render(request, model, caller, owner, id, null, false, 1, null, List.of());
        } catch (InvalidOperativeException invalid) {
            // The history rejects an entry with the exception of the operatives (HistoryService, ADR-053).
            if (htmx == null) {
                response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            }
            render(request, model, caller, owner, id, null, false, 1, data, HistoryErrors.of(invalid.violationCodes(), t));
        }
        return VIEW;
    }

    private HistoryOwner owner(final UUID id, final OperativeCaller caller) {
        return HistoryOwner.of(arbitrations.findById(id, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new ArbitrationNotFoundException(id)));
    }

    private void render(final HttpServletRequest request, final Model model, final OperativeCaller caller,
                        final HistoryOwner owner, final UUID id, final HistoryType filter,
                        final boolean includeDeleted, final int page, final String data, final List<HistoryForm.Error> errors) {
        var entries = query.history(owner, filter, includeDeleted,
                PageSizes.pageRequest(request, page, PageSize.HISTORY), caller);
        model.addAttribute("view", views.history(request,
                request.getContextPath() + ArbitrationPagesController.LIST_PATH + "/" + id + "/history", caller, filter,
                includeDeleted, entries, query.allowedTypes(caller), data, errors));
    }
}
