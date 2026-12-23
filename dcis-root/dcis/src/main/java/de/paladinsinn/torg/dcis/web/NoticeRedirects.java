/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.Notice;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/**
 * Sends a page request to the home page with a notification ({@link Notice}): the answer is {@code 303 See Other}, so
 * the browser loads the home page with GET whatever the method of the request was. HTMX follows no such answer into
 * the swapped element; it gets the header {@code HX-Redirect} with the original status instead and loads the whole
 * home page (ADR-021).
 */
@Slf4j
public final class NoticeRedirects {
    /** The response header that makes HTMX load another page. */
    public static final String HX_REDIRECT = "HX-Redirect";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private NoticeRedirects() {
    }

    /**
     * @param request  the request.
     * @param response the response, not committed yet.
     * @param notice   the notification that names the reason.
     * @param status   the status of the request, which an HTMX request gets together with {@code HX-Redirect}.
     */
    public static void send(final HttpServletRequest request, final HttpServletResponse response,
                            final Notice notice, final HttpStatus status) {
        String target = request.getContextPath() + notice.path();
        log.debug("Page request sent to the home page. path={}, notice={}", request.getRequestURI(), notice.code());
        if (PageRequests.isHtmx(request)) {
            response.setStatus(status.value());
            response.setHeader(HX_REDIRECT, target);
        } else {
            response.setStatus(HttpStatus.SEE_OTHER.value());
            response.setHeader(HttpHeaders.LOCATION, target);
        }
    }

    /**
     * Sends a request for a missing page, or for an object the reader may not see, to the home page with the notification
     * {@link Notice#NOT_FOUND}. The page handlers return the result as their view, so nothing else is rendered.
     *
     * @param request  the request.
     * @param response the response, not committed yet.
     * @return {@code null}: the response is complete.
     */
    public static String notFound(final HttpServletRequest request, final HttpServletResponse response) {
        send(request, response, Notice.NOT_FOUND, HttpStatus.NOT_FOUND);
        return null;
    }
}
