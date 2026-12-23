/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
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
 * Renders the error pages of the report and note pages. A report or note that the reader may not see, or that belongs
 * to another faction, looks exactly like a missing one (multi-tenancy concept: no existence leak): both lead back to
 * the last page with the notification {@code not-found}.
 */
@Slf4j
@ControllerAdvice(assignableTypes = {ReportPagesController.class, NotePagesController.class,
        ReportsHistoryPagesController.class})
@RequiredArgsConstructor
public class ReportsPagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception      the unknown faction, report, note, or operative.
     * @param authentication the user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler({UnknownFactionException.class, ReportNotFoundException.class,
            NoteToOperativesNotFoundException.class, OperativeNotFoundException.class})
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
     * @param authentication the user.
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
        return render(HttpStatus.FORBIDDEN, "error.forbidden.title", "reports.error.forbidden.text", authentication,
                request, response, model);
    }

    /**
     * @param exception      the rejected filter, for example a commander that the reader may not see.
     * @param authentication the user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 400 page.
     */
    @ExceptionHandler(InvalidFilterException.class)
    public String invalidFilter(
            final InvalidFilterException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return render(HttpStatus.BAD_REQUEST, "error.invalid-filter.title", "error.invalid-filter.text",
                authentication, request, response, model);
    }

    /**
     * @param exception      the rejected form.
     * @param authentication the user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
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
        Frame frame = views.frame(request, callers.from(authentication), selection.current(request));
        String path = request.getRequestURI().startsWith(request.getContextPath() + Frame.NOTES_TO_OPERATIVES)
                ? Frame.NOTES_TO_OPERATIVES : Frame.REPORTS;
        model.addAttribute("view", new ErrorView(frame, title, text, frame.url(path)));
        return VIEW;
    }
}
