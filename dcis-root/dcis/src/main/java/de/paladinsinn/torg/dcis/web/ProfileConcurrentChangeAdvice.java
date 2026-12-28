/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.web.UserProfilePagesController;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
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
 * The error page of the shared profile pages if somebody changed an operative while the closing of the account ended its
 * consent (ADR-041): the account stays open. It is no part of {@link LegalEntryPagesAdvice}, which answers for every page
 * of the DCIS and would replace the own answers of the other pages to a concurrent change.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@ControllerAdvice(assignableTypes = UserProfilePagesController.class)
@RequiredArgsConstructor
public class ProfileConcurrentChangeAdvice {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception      names the operative by its id.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 409 page: the action was rolled back, and the user may try it again.
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public String concurrentChange(final ConcurrentChangeException exception, final Authentication authentication,
                                   final HttpServletRequest request, final HttpServletResponse response,
                                   final Model model) {
        log.info("Action rolled back: concurrent change. type={}, id={}", exception.getType(), exception.getId());
        response.setStatus(HttpStatus.CONFLICT.value());
        model.addAttribute("view", views.error(views.frame(request, callers.from(authentication),
                selection.current(request)), "api.problem.concurrent-change.title",
                "api.problem.concurrent-change.detail"));
        return VIEW;
    }
}
