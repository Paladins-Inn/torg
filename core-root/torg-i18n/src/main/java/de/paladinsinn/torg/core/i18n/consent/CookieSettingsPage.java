/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

/**
 * The page on which the user of a request changes the cookie settings (ADR-067). {@code torg-security} supplies the
 * tab of the user profile; without such a page, the consent dialog opens again.
 */
@FunctionalInterface
public interface CookieSettingsPage {
    /**
     * @param request the current request.
     * @return the URL of the page, with the context path; empty if the user has none.
     */
    Optional<String> url(HttpServletRequest request);
}
