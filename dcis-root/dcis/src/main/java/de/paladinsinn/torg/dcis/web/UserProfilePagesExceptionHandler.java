/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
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
 * Renders the error pages of the user profile pages (ADR-056): an unknown profile and a profile the viewer may not
 * see lead alike back to the last page with the notification {@code not-found} ({@link HiddenProfiles}), a change the
 * viewer may not make answers 403, a concurrent change 409, and an unavailable Keycloak 503. The error pages lead back
 * to the list of the profiles.
 */
@Slf4j
@ControllerAdvice(assignableTypes = {UserProfilePagesController.class, UserProfileHistoryPagesController.class,
        HandlerPagesController.class})
@RequiredArgsConstructor
public class UserProfilePagesExceptionHandler {
    private static final String VIEW = "dcis/pages/error";

    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final UserProfileViewMapper profiles;

    /**
     * @param exception      the unknown profile.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler(UserProfileNotFoundException.class)
    public String notFound(
            final UserProfileNotFoundException exception,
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
        return render(HttpStatus.FORBIDDEN, "error.forbidden.title", "userProfiles.error.forbidden", authentication,
                request, response, model);
    }

    /**
     * @param exception      the profile changed since the user opened it.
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
        return render(HttpStatus.CONFLICT, "userProfiles.error.conflict.title", "userProfiles.error.conflict",
                authentication, request, response, model);
    }

    /**
     * @param exception      the failure of Keycloak.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 503 page.
     */
    @ExceptionHandler(IdentityProviderUnavailableException.class)
    public String unavailable(
            final IdentityProviderUnavailableException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        log.warn("Roles not changed: the identity provider is unavailable. reason={}", exception.getMessage());
        return render(HttpStatus.SERVICE_UNAVAILABLE, "userProfiles.error.identity-provider.title",
                "userProfiles.error.identity-provider", authentication, request, response, model);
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
        model.addAttribute("view", profiles.error(
                views.frame(request, callers.from(authentication), selection.current(request)), title, text));
        return VIEW;
    }
}
