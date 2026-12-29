/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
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

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * The history fragments of missions, briefings, and debriefs (ADR-053), loaded by the History tab of their detail
 * pages. Reading a mission history is public, like the mission itself; briefings and debriefs need a login. The data
 * object decides the faction; a request that names another faction gets 404.
 */
@Controller
@RequiredArgsConstructor
public class DataObjectHistoryPagesController {
    private static final String ID = "{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String MISSION = Frame.MISSIONS + "/" + ID + "/history";
    private static final String BRIEFING = Frame.BRIEFINGS + "/" + ID + "/history";
    private static final String DEBRIEF = Frame.DEBRIEFS + "/" + ID + "/history";
    private static final String VIEW = HistoryView.VIEW;

    private final MissionQuery missions;
    private final BriefingQuery briefings;
    private final DebriefQuery debriefs;
    private final HistoryQuery query;
    private final HistoryCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too (ADMIN, JUDGE, and ORGA only, ADR-007).
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(MISSION)
    public String missionHistory(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return show(request, model, authentication, type, includeDeleted, page, Frame.MISSIONS, id,
                caller -> HistoryOwner.of(requireMission(id, faction, caller)));
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment.
     */
    @PostMapping(MISSION)
    public String addToMission(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return add(request, response, model, authentication, type, data, htmx, Frame.MISSIONS, id,
                caller -> HistoryOwner.of(requireMission(id, faction, caller)));
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(BRIEFING)
    public String briefingHistory(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return show(request, model, authentication, type, includeDeleted, page, Frame.BRIEFINGS, id,
                caller -> HistoryOwner.of(requireBriefing(id, faction, caller)));
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment.
     */
    @PostMapping(BRIEFING)
    public String addToBriefing(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return add(request, response, model, authentication, type, data, htmx, Frame.BRIEFINGS, id,
                caller -> HistoryOwner.of(requireBriefing(id, faction, caller)));
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any.
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(DEBRIEF)
    public String debriefHistory(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return show(request, model, authentication, type, includeDeleted, page, Frame.DEBRIEFS, id,
                caller -> debriefOwner(id, faction, caller));
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any.
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment.
     */
    @PostMapping(DEBRIEF)
    public String addToDebrief(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String data,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return add(request, response, model, authentication, type, data, htmx, Frame.DEBRIEFS, id,
                caller -> debriefOwner(id, faction, caller));
    }

    private String show(
            final HttpServletRequest request,
            final Model model,
            final Authentication authentication,
            final String type,
            final boolean includeDeleted,
            final int page,
            final String path,
            final UUID id,
            final Function<OperativeCaller, HistoryOwner> owner) {
        OperativeCaller caller = callers.from(authentication);
        render(request, model, caller, owner.apply(caller), path, id, OperativeHistoryPagesController.type(type),
                includeDeleted, page, null, List.of());
        return VIEW;
    }

    private String add(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final Authentication authentication,
            final String type,
            final String data,
            final String htmx,
            final String path,
            final UUID id,
            final Function<OperativeCaller, HistoryOwner> ownerOf) {
        OperativeCaller caller = callers.from(authentication);
        HistoryOwner owner = ownerOf.apply(caller);
        try {
            command.add(owner, OperativeHistoryPagesController.type(type), data, caller);
            render(request, model, caller, owner, path, id, null, false, 1, null, List.of());
        } catch (InvalidDataException invalid) {
            rejected(request, response, model, caller, owner, path, id, data, htmx, HistoryErrors.of(invalid.violationCodes(), t));
        } catch (InvalidOperativeException invalid) {
            // The history rejects an entry with the exception of the operatives (HistoryService, ADR-053).
            rejected(request, response, model, caller, owner, path, id, data, htmx, HistoryErrors.of(invalid.violationCodes(), t));
        }
        return VIEW;
    }

    private void rejected(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final OperativeCaller caller,
            final HistoryOwner owner,
            final String path,
            final UUID id,
            final String data,
            final String htmx,
            final List<HistoryForm.Error> errors) {
        if (htmx == null) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        }
        render(request, model, caller, owner, path, id, null, false, 1, data, errors);
    }

    private void render(
            final HttpServletRequest request,
            final Model model,
            final OperativeCaller caller,
            final HistoryOwner owner,
            final String path,
            final UUID id,
            final HistoryType filter,
            final boolean includeDeleted,
            final int page,
            final String data,
            final List<HistoryForm.Error> errors) {
        var entries = query.history(owner, filter, includeDeleted,
                PageSizes.pageRequest(request, page, PageSize.HISTORY), caller);
        model.addAttribute("view", views.history(request, request.getContextPath() + path + "/" + id + "/history",
                caller, filter, includeDeleted, entries, query.allowedTypes(caller), data, errors));
    }

    private Mission requireMission(
            final UUID id, final String faction, final OperativeCaller caller) {
        return missions.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new MissionNotFoundException(faction, id));
    }

    private Briefing requireBriefing(
            final UUID id, final String faction, final OperativeCaller caller) {
        return briefings.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new BriefingNotFoundException(faction, id));
    }

    private HistoryOwner debriefOwner(final UUID id, final String faction, final OperativeCaller caller) {
        var debrief = debriefs.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new DebriefNotFoundException(faction, id));
        return HistoryOwner.of(debrief, requireBriefing(debrief.getBriefing(), faction, caller));
    }
}
