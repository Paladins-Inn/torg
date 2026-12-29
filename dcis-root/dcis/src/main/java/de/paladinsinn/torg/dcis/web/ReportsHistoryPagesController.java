/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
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
 * The history fragments of the reports and of the notes to operatives (ADR-053), owner types {@code REPORT} and
 * {@code NOTE_TO_OPERATIVE}: loaded by the History tab of the detail page and by the History modal of the edit page.
 * Reading needs the right to see the report or note; adding an entry needs a role that may add the type (history
 * service).
 */
@Controller
@RequiredArgsConstructor
public class ReportsHistoryPagesController {
    private static final String REPORT = ReportPagesController.LIST_PATH + "/{id:[0-9a-fA-F-]{36}}/history";
    private static final String NOTE = NotePagesController.LIST_PATH + "/{id:[0-9a-fA-F-]{36}}/history";
    private static final String VIEW = HistoryView.VIEW;

    private final ReportQuery reports;
    private final NoteToOperativesQuery notes;
    private final HistoryQuery query;
    private final HistoryCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(REPORT)
    public String reportHistory(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        render(request, model, reportOwner(id, faction, caller), ReportPagesController.LIST_PATH, id, caller,
                OperativeHistoryPagesController.type(type), includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * Adds a manual entry and answers with the refreshed fragment.
     *
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; HTMX only shows successful answers, so errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment, with the errors if the entry is invalid.
     */
    @PostMapping(REPORT)
    public String addToReport(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        add(request, response, model, htmx, reportOwner(id, faction, caller), ReportPagesController.LIST_PATH, id, caller,
                type, data);
        return VIEW;
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(NOTE)
    public String noteHistory(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        render(request, model, noteOwner(id, faction, caller), NotePagesController.LIST_PATH, id, caller,
                OperativeHistoryPagesController.type(type), includeDeleted, page, null, List.of());
        return VIEW;
    }

    /**
     * Adds a manual entry and answers with the refreshed fragment.
     *
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; HTMX only shows successful answers, so errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment, with the errors if the entry is invalid.
     */
    @PostMapping(NOTE)
    public String addToNote(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        add(request, response, model, htmx, noteOwner(id, faction, caller), NotePagesController.LIST_PATH, id, caller,
                type, data);
        return VIEW;
    }

    @SuppressWarnings("java:S107") // the data of one request; a parameter object would only hide it
    private void add(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final String htmx,
            final HistoryOwner owner,
            final String base,
            final UUID id,
            final OperativeCaller caller,
            final String type,
            final String data) {
        try {
            command.add(owner, OperativeHistoryPagesController.type(type), data, caller);
            render(request, model, owner, base, id, caller, null, false, 1, null, List.of());
        } catch (InvalidOperativeException invalid) {
            if (htmx == null) {
                response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            }
            render(request, model, owner, base, id, caller, null, false, 1, data, HistoryErrors.of(invalid.violationCodes(), t));
        }
    }

    @SuppressWarnings("java:S107") // the data of one request; a parameter object would only hide it
    private void render(
            final HttpServletRequest request,
            final Model model,
            final HistoryOwner owner,
            final String base,
            final UUID id,
            final OperativeCaller caller,
            final HistoryType filter,
            final boolean includeDeleted,
            final int page,
            final String data,
            final List<HistoryForm.Error> errors) {
        var entries = query.history(owner, filter, includeDeleted,
                new PageRequest(Math.max(page, 1) - 1, OperativeHistoryPagesController.PAGE_SIZE), caller);
        model.addAttribute("view", views.history(request, request.getContextPath() + base + "/" + id + "/history",
                caller, filter, includeDeleted, entries, query.allowedTypes(caller), data, errors));
    }

    private HistoryOwner reportOwner(final UUID id, final String faction, final OperativeCaller caller) {
        return HistoryOwner.of(reports.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new ReportNotFoundException(faction, id)));
    }

    private HistoryOwner noteOwner(final UUID id, final String faction, final OperativeCaller caller) {
        return HistoryOwner.of(notes.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new NoteToOperativesNotFoundException(faction, id)));
    }
}
