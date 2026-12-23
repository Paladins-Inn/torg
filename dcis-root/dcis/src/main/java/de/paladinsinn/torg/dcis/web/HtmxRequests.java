/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;

/**
 * Decides between the full page and the result fragment of a list page (ADR-021). An htmx request gets the fragment.
 * A history restore is an htmx request too: on back and forward, htmx loads the URL again and swaps the answer into
 * the whole {@code <body>}, so it gets the full page.
 */
final class HtmxRequests {
    /** The header that htmx sets on every request. */
    static final String REQUEST = "HX-Request";

    /** The header that htmx sets when it restores a page of the browser history. */
    static final String HISTORY_RESTORE = "HX-History-Restore-Request";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private HtmxRequests() {
    }

    /**
     * @param htmx    the value of the {@code HX-Request} header; {@code null} for a request of the browser.
     * @param request the request.
     * @return {@code true} if the request needs only the result fragment.
     */
    static boolean partial(final String htmx, final HttpServletRequest request) {
        return htmx != null && !"true".equalsIgnoreCase(request.getHeader(HISTORY_RESTORE));
    }

    /**
     * Names the headers that decide between the full page and the fragment, so a cache keeps both apart.
     *
     * @param response the response.
     */
    static void vary(final HttpServletResponse response) {
        response.addHeader(HttpHeaders.VARY, REQUEST);
        response.addHeader(HttpHeaders.VARY, HISTORY_RESTORE);
    }
}
