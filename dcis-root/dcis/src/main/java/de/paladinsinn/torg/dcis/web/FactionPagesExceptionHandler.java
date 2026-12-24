/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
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
 * Renders the error pages of the faction pages (ADR-043): an unknown or deleted faction leads back to the last page
 * with the notification {@code not-found}, a change by a user who is neither {@code ORGA} nor {@code ADMIN} answers 403,
 * and the delete of a faction with active operatives 409. The error pages lead back to the list of the factions.
 */
@Slf4j
@ControllerAdvice(assignableTypes = {FactionPagesController.class, FactionHistoryPagesController.class,
        FactionImagePagesController.class})
@RequiredArgsConstructor
public class FactionPagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final FactionViewMapper factions;

    /**
     * @param exception      the unknown or deleted faction.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler(FactionNotFoundException.class)
    public String notFound(
            final FactionNotFoundException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return NoticeRedirects.notFound(request, response);
    }

    /**
     * @param exception      the denied change.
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
        return render(HttpStatus.FORBIDDEN, "error.forbidden.title", "factions.error.forbidden", authentication,
                request, response, model);
    }

    /**
     * @param exception      the faction that still has active operatives.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 409 page.
     */
    @ExceptionHandler(FactionInUseException.class)
    public String inUse(
            final FactionInUseException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Faction not deleted: active operatives. faction={}, operatives={}", exception.getSlug(),
                exception.getOperatives());
        return render(HttpStatus.CONFLICT, "factions.error.in-use.title", "factions.error.in-use", authentication,
                request, response, model);
    }

    /**
     * @param exception      the change of a faction that another user changed after the form was opened (to-do 37).
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 409 page "Changed by another user".
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public String concurrentChange(
            final ConcurrentChangeException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.info("Faction not changed: changed by another user. faction={}", exception.getId());
        return render(HttpStatus.CONFLICT, "factions.error.conflict.title", "factions.error.conflict",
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
        model.addAttribute("view", factions.error(
                views.frame(request, callers.from(authentication), selection.current(request)), title, text));
        return VIEW;
    }
}
