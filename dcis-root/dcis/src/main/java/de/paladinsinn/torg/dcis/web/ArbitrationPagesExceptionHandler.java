/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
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
 * Renders the error answers of the arbitration pages (ADR-060): an unknown arbitration, one that the user may not
 * see, and a subject that the user may not challenge lead alike back to the last page with the notification
 * {@code not-found}; a change that the user may not make answers with the 403 page, which leads back to the list of
 * the arbitrations.
 */
@Slf4j
@ControllerAdvice(assignableTypes = {ArbitrationPagesController.class, ArbitrationHistoryPagesController.class})
@RequiredArgsConstructor
public class ArbitrationPagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception the unknown or hidden arbitration or subject.
     * @param request   the request.
     * @param response  the response.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler({ArbitrationNotFoundException.class, ArbitrationSubjectNotFoundException.class})
    public String notFound(final RuntimeException exception, final HttpServletRequest request,
                           final HttpServletResponse response) {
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
    public String forbidden(final OperativeAccessDeniedException exception, final Authentication authentication,
                            final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        log.info("Arbitration page refused: {}", exception.getMessage());
        response.setStatus(HttpStatus.FORBIDDEN.value());
        Frame frame = views.frame(request, callers.from(authentication), selection.current(request));
        model.addAttribute("view", new ErrorView(frame, "error.forbidden.title", "arbitration.error.forbidden",
                frame.url(ArbitrationPagesController.LIST_PATH)));
        return VIEW;
    }
}
