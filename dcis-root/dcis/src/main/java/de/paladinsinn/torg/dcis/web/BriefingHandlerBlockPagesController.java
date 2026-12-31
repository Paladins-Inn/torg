/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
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
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The page of the handlers blocked from a briefing (ADR-056): the commander of the briefing, a judge, or an admin blocks
 * the handlers of the registered operatives and lifts the blocks. The use cases decide who may; a briefing that the
 * caller may not see looks like a missing one. A request that names another faction ({@code faction} parameter) gets
 * 404.
 */
@Controller
@RequiredArgsConstructor
public class BriefingHandlerBlockPagesController {
    private static final String PAGE = Frame.BRIEFINGS + "/{id:" + PageSupport.UUID_PATTERN + "}/blocked-handlers";
    private static final String VIEW = "dcis/pages/briefingHandlerBlocks";

    private final BriefingQuery briefings;
    private final BriefingHandlerBlockQuery query;
    private final BriefingHandlerBlockCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final BriefingViewMapper mapper;
    private final MessageLocalizer t;

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any; it must be the faction of the briefing.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the page with the blocked handlers and the handlers to block.
     */
    @GetMapping(PAGE)
    public String page(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return render(request, model, id, faction, callers.from(authentication), List.of());
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param handler        the id of the user profile of the handler.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the page, or the page with the errors.
     */
    @PostMapping(PAGE + "/block")
    public String block(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String handler,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, handler, authentication, request, response, model,
                (caller, target) -> command.block(faction, id, target, caller));
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param handler        the id of the user profile of the handler.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the page, or the page with the errors.
     */
    @PostMapping(PAGE + "/unblock")
    public String unblock(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String handler,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, handler, authentication, request, response, model,
                (caller, target) -> command.unblock(faction, id, target, caller));
    }

    @SuppressWarnings("java:S107") // the data of one request; a parameter object would only hide it
    private String change(
            final UUID id,
            final String faction,
            final String handler,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final Change change) {
        OperativeCaller caller = callers.from(authentication);
        Optional<UUID> target = uuid(handler);
        List<String> errors;
        if (target.isEmpty()) {
            errors = List.of(ViolationMessages.message(Violation.of("handler", Violation.UNKNOWN_HANDLER,
                    String.valueOf(handler)), t));
        } else {
            try {
                change.apply(caller, target.get());
                return PageSupport.redirect(request, Frame.BRIEFINGS + "/" + id + "/blocked-handlers");
            } catch (InvalidDataException invalid) {
                errors = PageSupport.messages(invalid, t);
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        return render(request, model, id, faction, caller, errors);
    }

    private String render(final HttpServletRequest request, final Model model, final UUID id, final String faction,
                          final OperativeCaller caller, final List<String> errors) {
        Briefing briefing = briefings.findByIdForRequest(id, faction, false, caller)
                .orElseThrow(() -> new BriefingNotFoundException(faction, id));
        model.addAttribute("view", mapper.handlerBlocks(views.frame(request, caller, briefing.getFaction()), id,
                query.blockedHandlers(faction, id, caller), query.blockableHandlers(faction, id, caller), errors));
        return VIEW;
    }

    private static Optional<UUID> uuid(final String value) {
        try {
            return Optional.of(UUID.fromString(value.strip()));
        } catch (IllegalArgumentException | NullPointerException invalid) {
            return Optional.empty();
        }
    }

    /** One change of the handler blocks. */
    @FunctionalInterface
    private interface Change {
        void apply(OperativeCaller caller, UUID handler);
    }
}
