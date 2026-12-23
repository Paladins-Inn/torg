/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Unknown paths: a page request for a path that no controller serves leads back to the last page with the notification
 * {@code not-found}. Every other request, such as a missing static resource or an unknown path of the REST API or of
 * the actuator, keeps its real 404: the handler throws the exception again, and Spring answers as before.
 */
@ControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class NotFoundPagesAdvice {
    /**
     * @param exception the unknown path.
     * @param request   the request.
     * @param response  the response.
     * @return {@code null}: the response is complete.
     * @throws Exception the same exception for a request that is no page request.
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public String unknownPath(final Exception exception, final HttpServletRequest request,
                              final HttpServletResponse response) throws Exception {
        if (!PageRequests.isPage(request)) {
            throw exception;
        }
        return NoticeRedirects.notFound(request, response);
    }
}
