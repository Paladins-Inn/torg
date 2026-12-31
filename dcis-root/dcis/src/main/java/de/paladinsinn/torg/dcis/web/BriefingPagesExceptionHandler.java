/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefExistsException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.ui.Model;

/**
 * The error pages of the mission, briefing, debrief, activity, and history pages: an object that does not exist or is
 * not visible leads back to the last page with the notification {@code not-found}; denied access answers 403, and a
 * concurrent change 409.
 */
@Slf4j
@ControllerAdvice(assignableTypes = {MissionPagesController.class, BriefingPagesController.class,
        BriefingHandlerBlockPagesController.class,
        DebriefPagesController.class, ActivityPagesController.class, DataObjectHistoryPagesController.class})
@RequiredArgsConstructor
public class BriefingPagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception      the unknown faction or data object.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler({UnknownFactionException.class, MissionNotFoundException.class,
            BriefingNotFoundException.class, DebriefNotFoundException.class, OperativeNotFoundException.class,
            UserProfileNotFoundException.class})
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
     * @param exception      the change of the data by another user, or a second debrief of a briefing.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 409 page.
     */
    @ExceptionHandler({ConcurrentChangeException.class, DebriefExistsException.class})
    public String conflict(
            final RuntimeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Change rejected as conflict. path={}, reason={}", request.getRequestURI(), exception.getMessage());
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
