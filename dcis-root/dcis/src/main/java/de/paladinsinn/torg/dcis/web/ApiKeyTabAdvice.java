/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

/**
 * Adds the API keys tab to the detail page of a user profile for its owner, judges, and admins (ADR-061,
 * {@link ApiKeyVisibility}). The tab is a model attribute of its own,
 * next to the view of the profile page, so the page and its view model stay unchanged: {@code apiKeysUrl} is the
 * fragment of the tab for a viewer who manages the keys of the profile and missing otherwise; {@code apiKeysActive} is {@code true} if the request
 * asks for the tab with {@code ?tab=api-keys}.
 */
@ControllerAdvice(assignableTypes = UserProfilePagesController.class)
@RequiredArgsConstructor
public class ApiKeyTabAdvice {
    /** The model attribute of the URL of the fragment of the tab. */
    static final String URL = "apiKeysUrl";
    /** The model attribute of the request for the tab. */
    static final String ACTIVE = "apiKeysActive";

    private final OperativeCallerFactory callers;

    /**
     * @param id             the id of the shown profile; {@code null} on pages without a profile.
     * @param authentication the user, if any.
     * @param request        the request.
     * @return the URL of the fragment of the API keys tab; {@code null} if the viewer neither owns the profile nor is
     *         judge or admin.
     */
    @ModelAttribute(URL)
    public String apiKeysUrl(
            @PathVariable(name = "id", required = false) final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        if (id == null) {
            return null;
        }
        OperativeCaller caller = callers.from(authentication);
        return ApiKeyVisibility.managesKeys(id, caller) ? request.getContextPath() + ApiKeyPagesController.KEYS.replace(
                "{id:" + PageSupport.UUID_PATTERN + "}", id.toString()) : null;
    }

    /**
     * @param tab the requested tab.
     * @return {@code true} if the request asks for the API keys tab.
     */
    @ModelAttribute(ACTIVE)
    public boolean apiKeysActive(@RequestParam(name = "tab", required = false) final String tab) {
        return ApiKeyPagesController.TAB.equals(tab);
    }
}
