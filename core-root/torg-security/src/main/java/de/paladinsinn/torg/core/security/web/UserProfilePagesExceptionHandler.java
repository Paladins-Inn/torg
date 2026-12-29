/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * The error pages of the shared profile pages (ADR-064): a missing or hidden profile or key answers 404, a denied
 * change 403, a concurrent change 409, and an unreachable identity provider 503. A full page renders the layout view of
 * the application; an HTMX request for a tab gets the error fragment. The messages name no profile.
 */
@ControllerAdvice(assignableTypes = {UserProfilePagesController.class, UserProfileApiKeyPagesController.class,
        UserProfileHistoryChangesController.class})
@RequiredArgsConstructor
public class UserProfilePagesExceptionHandler {
    private static final String FRAGMENT = "torg/user-profile/error";

    private final UserProfileWebSettings settings;

    /**
     * @param exception the missing or hidden profile or key.
     * @param request   the request.
     * @param response  the response.
     * @param model     the model.
     * @return the error page.
     */
    @ExceptionHandler({ProfileNotFoundException.class, ApiKeyNotFoundException.class,
            ProfileHistoryEntryNotFoundException.class})
    public String notFound(final RuntimeException exception, final HttpServletRequest request,
                           final HttpServletResponse response, final Model model) {
        return error(HttpStatus.NOT_FOUND, "not-found", request, response, model);
    }

    /**
     * @param exception the denied change.
     * @param request   the request.
     * @param response  the response.
     * @param model     the model.
     * @return the error page.
     */
    @ExceptionHandler(ProfileAccessDeniedException.class)
    public String forbidden(final ProfileAccessDeniedException exception, final HttpServletRequest request,
                            final HttpServletResponse response, final Model model) {
        return error(HttpStatus.FORBIDDEN, "forbidden", request, response, model);
    }

    /**
     * @param exception the concurrent change.
     * @param request   the request.
     * @param response  the response.
     * @param model     the model.
     * @return the error page.
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public String conflict(final ConcurrentChangeException exception, final HttpServletRequest request,
                           final HttpServletResponse response, final Model model) {
        return error(HttpStatus.CONFLICT, "conflict", request, response, model);
    }

    /**
     * @param exception the failure of the identity provider.
     * @param request   the request.
     * @param response  the response.
     * @param model     the model.
     * @return the error page.
     */
    @ExceptionHandler(IdentityProviderUnavailableException.class)
    public String unavailable(final IdentityProviderUnavailableException exception, final HttpServletRequest request,
                              final HttpServletResponse response, final Model model) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "identity-provider", request, response, model);
    }

    private String error(final HttpStatus status, final String reason, final HttpServletRequest request,
                         final HttpServletResponse response, final Model model) {
        response.setStatus(status.value());
        UserProfileTexts t = UserProfileTexts.forLocale(LocaleContextHolder.getLocale());
        String title = t.text("user-profile.error." + reason + ".title");
        ErrorView view = new ErrorView(title, t.text("user-profile.error." + reason + ".text"),
                request.getContextPath() + settings.basePath() + "/me");
        if (request.getHeader("HX-Request") != null) {
            model.addAttribute("view", view);
            model.addAttribute("t", t);
            return FRAGMENT;
        }
        model.addAttribute(UserProfilePage.MODEL, new UserProfilePage(title, UserProfilePage.Kind.ERROR, view, t));
        return settings.layoutView();
    }
}
