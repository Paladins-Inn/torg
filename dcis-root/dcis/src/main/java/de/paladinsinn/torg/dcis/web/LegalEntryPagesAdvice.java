/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.web.UserProfilePagesController;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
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
 * The error page of every page controller of the DCIS for an action that did not take place, because its legal history
 * entry could not be written (ADR-053).
 */
@Slf4j
@ControllerAdvice(basePackageClasses = LegalEntryPagesAdvice.class,
        // The closing of an account ends the consents to the naming of its operatives (ADR-041).
        assignableTypes = UserProfilePagesController.class)
@RequiredArgsConstructor
public class LegalEntryPagesAdvice {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param exception      names the data object by its id.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 503 page: the action was rolled back, and the user may try it again.
     */
    @ExceptionHandler(LegalEntryNotWrittenException.class)
    public String notWritten(final LegalEntryNotWrittenException exception, final Authentication authentication,
                             final HttpServletRequest request, final HttpServletResponse response,
                             final Model model) {
        log.warn("Action rolled back: no legal history entry. type={}, id={}, error={}", exception.getOwnerType(),
                exception.getOwnerId(), exception.getCause().getClass().getName());
        response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        model.addAttribute("view", views.error(views.frame(request, callers.from(authentication),
                selection.current(request)), "error.legal-entry.title", "error.legal-entry.text"));
        return VIEW;
    }
}
