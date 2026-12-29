/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import de.paladinsinn.torg.core.i18n.consent.CookieConsent;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Switches the language on {@code ?lang=<tag>} or the alias {@code ?hl=<tag>} and remembers it in the cookie. The
 * parameter {@code lang} wins if a request has both. Tags that are not supported (or malformed) are ignored.
 *
 * <p>If the visitor does not allow the lasting cookie, only a switch on a page of the application remembers the
 * language. A link of another site, a bookmark, and {@code ?page-lang=<tag>} then change the language of the one page
 * (ADR-067).</p>
 */
@RequiredArgsConstructor
public class LanguageParamInterceptor implements HandlerInterceptor {
    /** The origin of the request as the browser reports it; an old browser reports none. */
    private static final String FETCH_SITE = "Sec-Fetch-Site";

    private final TorgI18nProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (RequestContextUtils.getLocaleResolver(request) instanceof TorgLocaleResolver resolver) {
            var tag = request.getParameter(properties.getParamName());
            for (var alias : properties.getAliasParamNames()) {
                tag = tag != null ? tag : request.getParameter(alias);
            }
            if (tag == null) {
                resolver.match(request.getParameter(properties.getPageParamName()))
                        .ifPresent(locale -> resolver.useOnce(request, locale));
            } else if (remembers(request)) {
                resolver.match(tag).ifPresent(locale -> resolver.setLocale(request, response, locale));
            } else {
                resolver.match(tag).ifPresent(locale -> resolver.useOnce(request, locale));
            }
        }
        return true;
    }

    private boolean remembers(HttpServletRequest request) {
        var origin = request.getHeader(FETCH_SITE);
        return origin == null || "same-origin".equals(origin) || CookieConsent.of(request, properties).language();
    }
}
