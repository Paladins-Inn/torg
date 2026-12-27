/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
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
import org.springframework.web.servlet.View;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The page that assigns an operative to another owner (ADR-041): ORGA, JUDGE, and ADMIN choose the user profile of a
 * handler, whatever the state of the operative and with or without a present owner. The use case checks the role again
 * when the form is sent. The operative decides the faction; a request that names another faction gets 404.
 */
@Controller
@RequiredArgsConstructor
public class OperativeOwnerPagesController {
    private static final String OWNER = Frame.OPERATIVES + "/{id:[0-9a-fA-F-]{36}}/owner";
    private static final String VIEW = "dcis/pages/assignOwner";

    private final OperativeQuery operatives;
    private final OperativeOwnerCommand owners;
    /** The handlers of the select box; a searchable picker helps above 20 (ADR-034). */
    private final OperativeOwnerQuery handlers;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the page with the handler profiles to choose from.
     */
    @GetMapping(OWNER)
    public String form(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        if (!OperativeVisibility.canAssignOwner(operative, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        model.addAttribute("view", views.assignOwner(views.frame(request, caller, operative.getFaction()), operative,
                handlers.candidates(caller), null, null, List.of(), null));
        return VIEW;
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param owner          the id of the chosen user profile.
     * @param historyEntry   the text of the history entry; blank for the default text (ADR-053).
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the operative, or the page with the errors.
     */
    @PostMapping(OWNER)
    public String assign(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String owner,
            @RequestParam(required = false) final String historyEntry,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        try {
            owners.assignOwner(operative.getFaction(), id, profileId(owner), historyEntry, caller);
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + Frame.OPERATIVES + "/" + id;
        } catch (InvalidOperativeException invalid) {
            List<String> errors = new ArrayList<>();
            List<String> ownerErrors = new ArrayList<>();
            invalid.violationCodes().forEach(violation -> {
                String message = ViolationMessages.message(violation, t);
                errors.add(message);
                if ("owner".equals(violation.field())) {
                    ownerErrors.add(message);
                }
            });
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", views.assignOwner(views.frame(request, caller, operative.getFaction()),
                    operative, handlers.candidates(caller), owner, historyEntry, errors,
                    ownerErrors.isEmpty() ? null : String.join(" ", ownerErrors)));
            return VIEW;
        }
    }

    private Operative require(final UUID id, final String faction) {
        return operatives.findByIdForRequest(id, faction)
                .orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }

    /** A malformed id is no profile: the use case reports the missing owner at the field. */
    private static UUID profileId(final String owner) {
        try {
            return owner == null || owner.isBlank() ? null : UUID.fromString(owner.strip());
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }
}
