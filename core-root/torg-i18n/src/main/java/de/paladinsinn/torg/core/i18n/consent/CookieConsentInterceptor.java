/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

/** Provides the {@link CookieConsentView} to the layout of every page (ADR-067). */
@RequiredArgsConstructor
public class CookieConsentInterceptor implements HandlerInterceptor {
    private final TorgI18nProperties properties;

    @Override
    public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response,
                             final Object handler) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        CookieConsentView.of(request, CookieConsent.of(request, properties),
                properties.getConsentExemptPaths().contains(path)).applyTo(request);
        return true;
    }
}
