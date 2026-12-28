/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.message.UserToasts;
import org.springframework.context.annotation.AnnotationConfigUtils;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.GenericWebApplicationContext;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/** A request of an application with the shared component of the toasts (ADR-024), for tests without a Spring Boot context. */
final class ToastContext {
    private ToastContext() {
    }

    /**
     * @param request a request.
     * @return the request, now the current one of the thread; its toasts show their code as text.
     */
    static MockHttpServletRequest in(final MockHttpServletRequest request) {
        var context = new GenericWebApplicationContext(request.getServletContext());
        context.registerBean(UserToasts.class,
                () -> new UserToasts(List.of((code, arguments, locale) -> Optional.of(code)), Clock.systemUTC()));
        AnnotationConfigUtils.registerAnnotationConfigProcessors(context);
        context.refresh();
        request.getServletContext().setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }
}
