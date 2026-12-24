/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/**
 * Tells the requests for pages of the UI apart from all other requests: the REST API, the actuator, the OpenAPI
 * documents, the login and logout of Spring Security, static resources, and every path whose last segment looks like
 * a file name. Only a page request leads to a page with a notification, and only a page is a last page to return to
 * ({@link LastPage}); every other request keeps its status code, for example 401 or 404.
 */
public final class PageRequests {
    /** The paths below the context path that are no pages, and the paths below them. */
    private static final List<String> OTHER = List.of("/api", "/actuator", "/swagger-ui", "/v3/api-docs", "/images",
            "/webjars", "/themes", "/torg/flags", "/torg/js", "/js", "/css", "/error", "/oauth2", "/login", "/logout");
    /** The header that HTMX sends with each of its requests (ADR-021). */
    private static final String HX_REQUEST = "HX-Request";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private PageRequests() {
    }

    /**
     * @param request the request.
     * @return {@code true} if the request asks for a page of the UI.
     */
    public static boolean isPage(final HttpServletRequest request) {
        return isPagePath(request.getRequestURI().substring(request.getContextPath().length()));
    }

    /**
     * @param path a path below the context path, starting with a slash, without query.
     * @return {@code true} if the path is a page of the UI.
     */
    public static boolean isPagePath(final String path) {
        boolean other = OTHER.stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"));
        return !other && !path.substring(path.lastIndexOf('/') + 1).contains(".");
    }

    /**
     * @param request the request.
     * @return {@code true} if HTMX sent the request; it then follows a redirect only with the header
     *         {@code HX-Redirect}.
     */
    public static boolean isHtmx(final HttpServletRequest request) {
        return request.getHeader(HX_REQUEST) != null;
    }
}
