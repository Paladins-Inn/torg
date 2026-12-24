/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotAssignableException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Renders the error pages of the UI. An operative of another faction looks exactly like a missing one (multi-tenancy
 * concept: no existence leak): both lead back to the last page with the notification {@code not-found}.
 */
@Slf4j
@ControllerAdvice(assignableTypes = {OperativePagesController.class, OperativeHistoryPagesController.class,
        OperativeOwnerPagesController.class})
@RequiredArgsConstructor
public class OperativePagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception the unknown faction or operative.
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler({UnknownFactionException.class, OperativeNotFoundException.class})
    public String notFound(
            final RuntimeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return NoticeRedirects.notFound(request, response);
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

    /**
     * @param exception the pseudonymized, retired operative, which must be reactivated first (ADR-041).
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return the 409 page.
     */
    @ExceptionHandler(OperativePseudonymizedException.class)
    public String pseudonymized(
            final OperativePseudonymizedException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Operative not changed: pseudonymized. path={}", request.getRequestURI());
        return render(HttpStatus.CONFLICT, "error.pseudonymized.title", "error.pseudonymized.text", authentication,
                request, response, model);
    }

    /**
     * @param exception the change of an operative that another user changed after the form was opened (to-do 37).
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return the 409 page "Changed by another user".
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public String concurrentChange(
            final ConcurrentChangeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Operative not changed: changed by another user. operative={}", exception.getId());
        return render(HttpStatus.CONFLICT, "operatives.error.conflict.title", "operatives.error.conflict",
                authentication, request, response, model);
    }

    /**
     * @param exception the operative that has an owner or is retired, so it gets no new owner (ADR-041).
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return the 409 page.
     */
    @ExceptionHandler(OperativeNotAssignableException.class)
    public String notAssignable(
            final OperativeNotAssignableException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Operative owner not assigned: owned or retired. path={}", request.getRequestURI());
        return render(HttpStatus.CONFLICT, "operative.owner.not-assignable.title", "operative.owner.not-assignable",
                authentication, request, response, model);
    }

    /**
     * @param exception the rejected form.
     * @param authentication the user, if any.
     * @param request the request.
     * @param response the response.
     * @param model the model.
     * @return the 403 page for requests of other sites, the 400 page for a form of another faction.
     */
    @ExceptionHandler(RejectedFormException.class)
    public String rejected(
            final RejectedFormException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Form rejected. reason={}, path={}", exception.reason(), request.getRequestURI());
        if (exception.reason() == RejectedFormException.Reason.CROSS_SITE) {
            return render(HttpStatus.FORBIDDEN, "error.cross-site.title", "error.cross-site.text", authentication,
                    request, response, model);
        }
        return render(HttpStatus.BAD_REQUEST, "error.faction-changed.title", "error.faction-changed.text",
                authentication, request, response, model);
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
                views.frame(request, callers.from(authentication), selection.current(request)), title, text));
        return VIEW;
    }
}
