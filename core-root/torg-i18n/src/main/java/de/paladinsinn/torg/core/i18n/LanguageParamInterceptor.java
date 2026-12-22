/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Switches the language on {@code ?lang=<tag>} or the alias {@code ?hl=<tag>} and remembers it in the cookie. The
 * parameter {@code lang} wins if a request has both. Tags that are not supported (or
 * malformed) are ignored.
 */
public class LanguageParamInterceptor implements HandlerInterceptor {
    private final TorgI18nProperties properties;

    public LanguageParamInterceptor(TorgI18nProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var tag = request.getParameter(properties.getParamName());
        for (var alias : properties.getAliasParamNames()) {
            tag = tag != null ? tag : request.getParameter(alias);
        }
        if (tag != null && RequestContextUtils.getLocaleResolver(request) instanceof TorgLocaleResolver resolver) {
            resolver.match(tag).ifPresent(locale -> resolver.setLocale(request, response, locale));
        }
        return true;
    }
}
