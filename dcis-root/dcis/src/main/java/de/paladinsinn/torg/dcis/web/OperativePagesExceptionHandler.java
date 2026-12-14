/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Renders the error pages of the UI. An operative of another faction looks exactly like a missing one (multi-tenancy
 * concept: no existence leak).
 */
@ControllerAdvice(assignableTypes = OperativePagesController.class)
@RequiredArgsConstructor
public class OperativePagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final Factions factions;
    private final DcisViewMapper views;

    /**
     * @param exception the unknown faction or operative.
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return the 404 page.
     */
    @ExceptionHandler({UnknownFactionException.class, OperativeNotFoundException.class})
    public String notFound(
            final RuntimeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return render(HttpStatus.NOT_FOUND, "error.not-found.title", "error.not-found.text", authentication,
                request, response, model);
    }

    /**
     * @param exception the denied access.
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return the 403 page.
     */
    @ExceptionHandler(OperativeAccessDeniedException.class)
    public String forbidden(
            final OperativeAccessDeniedException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return render(HttpStatus.FORBIDDEN, "error.forbidden.title", "error.forbidden.text", authentication,
                request, response, model);
    }

    private String render(
            final HttpStatus status,
            final String title,
            final String text,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        response.setStatus(status.value());
        model.addAttribute("view", views.error(
                views.frame(request, callers.from(authentication), factions.defaultFaction()), title, text));
        return VIEW;
    }
}
