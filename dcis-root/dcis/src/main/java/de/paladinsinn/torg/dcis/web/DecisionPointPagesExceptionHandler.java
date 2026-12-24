/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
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
 * The error answers of the pages of the decision points (ADR-062). A missing decision point, a deleted one, and an
 * unrated one that the reader may not see give the same answer: the last page or the home page with the notification
 * {@code not-found} ({@link NoticeRedirects#notFound}), so the answer never tells whether an unrated decision point
 * exists.
 */
@Slf4j
@ControllerAdvice(assignableTypes = DecisionPointPagesController.class)
@RequiredArgsConstructor
public class DecisionPointPagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception      the missing, deleted, or hidden decision point, or an unknown faction.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return {@code null}: the response is complete.
     */
    @ExceptionHandler({DecisionPointNotFoundException.class, UnknownFactionException.class})
    public String notFound(
            final RuntimeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return NoticeRedirects.notFound(request, response);
    }

    /**
     * @param exception      the denied access.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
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
     * @param exception      the change of the decision point or of an XP account by another user.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 409 page.
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public String conflict(
            final ConcurrentChangeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Decision point change rejected as conflict. path={}, reason={}", request.getRequestURI(),
                exception.getMessage());
        return render(HttpStatus.CONFLICT, "error.conflict.title", "error.conflict.text", authentication, request,
                response, model);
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
