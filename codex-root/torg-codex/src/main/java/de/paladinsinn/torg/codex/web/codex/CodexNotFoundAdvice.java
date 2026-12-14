/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

/**
 * Renders the reader's not-found page for browser requests to paths without a handler, which the former reader
 * catch-all route used to answer (see {@link CatalogRouteRegistrar}).
 *
 * <p>Requests below {@code /api} and {@code /admin} and requests that do not accept HTML keep Spring's default
 * handling: the handler re-throws, and the remaining exception resolvers process the original exception.</p>
 */
@ControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
@Slf4j
public class CodexNotFoundAdvice {

    private final CodexViewMapper viewMapper;

    /**
     * @param exception      the missing route
     * @param request        request
     * @param response       response
     * @param authentication caller
     * @param model          view model
     * @return the not-found page
     * @throws NoResourceFoundException for API, admin and non-HTML requests
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public String handleUnknownPath(
            final NoResourceFoundException exception,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Authentication authentication,
            final Model model) throws NoResourceFoundException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (isAdminOrApi(path) || !acceptsHtml(request)) {
            throw exception;
        }
        log.atInfo()
                .addKeyValue("outcome", "not-found")
                .log("Unknown reader path requested");
        return CatalogPages.renderNotFound(viewMapper, null, authentication, response, model,
                "Entry Not Found", "The requested codex category could not be found.");
    }

    private static boolean isAdminOrApi(final String path) {
        return "/api".equals(path) || path.startsWith("/api/") || "/admin".equals(path) || path.startsWith("/admin/");
    }

    private static boolean acceptsHtml(final HttpServletRequest request) {
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        if (accept == null || accept.isBlank()) {
            return true;
        }
        List<MediaType> accepted = MediaType.parseMediaTypes(accept);
        return accepted.stream().anyMatch(type -> type.includes(MediaType.TEXT_HTML));
    }
}
