/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * Hands the toasts of a request on before its answer is written (ADR-024): a redirect keeps them for its target, and an
 * answer to an HTMX request carries them in its header. A page takes them itself in the toast region.
 */
@Slf4j
@RequiredArgsConstructor
class UserToastInterceptor implements HandlerInterceptor {
    private static final String REDIRECT = "redirect:";

    private final UserToasts toasts;

    @Override
    public void postHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler,
                           final ModelAndView view) {
        if (view == null || view.getViewName() == null) {
            return;
        }
        try {
            if (view.getViewName().startsWith(REDIRECT)) {
                if (!toasts.keep(request, view.getViewName().substring(REDIRECT.length()))) {
                    log.debug("Toasts of a redirect not shown: the user has no session. path={}",
                            request.getRequestURI());
                }
            } else if (request.getHeader("HX-Request") != null
                    && request.getHeader("HX-History-Restore-Request") == null) {
                toasts.answer(request, response, LocaleContextHolder.getLocale());
            }
        } catch (RuntimeException failure) {
            log.warn("Toasts of a request not shown. path={}, reason={}", request.getRequestURI(), failure.toString());
        }
    }
}
