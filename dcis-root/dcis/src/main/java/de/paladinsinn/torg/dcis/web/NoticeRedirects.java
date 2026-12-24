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
 * Sends a page request to a page with a notification ({@link Notice}), which the page shows as a toast: the answer is
 * {@code 303 See Other}, so the browser loads the page with GET whatever the method of the request was. HTMX follows
 * no such answer into the swapped element; it gets the header {@code HX-Redirect} with the original status instead
 * and loads the whole page (ADR-021, ADR-043). A missing page or object is the exception for HTMX: it stays on its
 * page and shows the notification in place ({@link #notFound}).
 */
@Slf4j
public final class NoticeRedirects {
    /** The response header that makes HTMX load another page. */
    public static final String HX_REDIRECT = "HX-Redirect";
    /** The response header that makes HTMX fire events on the element of the request. */
    public static final String HX_TRIGGER = "HX-Trigger";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private NoticeRedirects() {
    }

    /**
     * Sends the request to the home page with the notification.
     *
     * @param request  the request.
     * @param response the response, not committed yet.
     * @param notice   the notification that names the reason.
     * @param status   the status of the request, which an HTMX request gets together with {@code HX-Redirect}.
     */
    public static void send(final HttpServletRequest request, final HttpServletResponse response,
                            final Notice notice, final HttpStatus status) {
        send(request, response, notice, notice.path(), status);
    }

    /**
     * Answers a request for a missing page, or for an object the reader may not see, with the notification
     * {@link Notice#NOT_FOUND}. Every case gives the same answer, so the answer does not tell whether the object
     * exists.
     * <ul>
     *     <li>A page request goes back to the page that it came from ({@link LastPage}); without such a page, it goes
     *     to the home page. The page shows the notification as a toast.</li>
     *     <li>An HTMX request stays on its page: the page that it came from is still open, and loading it again could
     *     repeat the failing request without end. The answer is {@code 404} without a body and with the header
     *     {@code HX-Trigger} ({@link Notice#trigger()}); {@code dcis.js} shows the toast and puts an error mark at the
     *     element of the request (ADR-024).</li>
     * </ul>
     * The page handlers return the result as their view, so nothing else is rendered.
     *
     * @param request  the request.
     * @param response the response, not committed yet.
     * @return {@code null}: the response is complete.
     */
    public static String notFound(final HttpServletRequest request, final HttpServletResponse response) {
        if (PageRequests.isHtmx(request)) {
            log.debug("HTMX request answered with a notification in place. path={}, notice={}",
                    request.getRequestURI(), Notice.NOT_FOUND.code());
            response.setStatus(HttpStatus.NOT_FOUND.value());
            response.setHeader(HX_TRIGGER, Notice.NOT_FOUND.trigger());
            return null;
        }
        String path = LastPage.withNotice(request, Notice.NOT_FOUND).orElse(Notice.NOT_FOUND.path());
        send(request, response, Notice.NOT_FOUND, path, HttpStatus.NOT_FOUND);
        return null;
    }

    /**
     * Answers a signed-in user who opened a page for administrators with the notification
     * {@link Notice#ACCESS_DENIED_ADMIN}. A page request goes back to the page that it came from ({@link LastPage}),
     * or to the home page; an HTMX request stays on its page and gets {@code 403} with the header {@code HX-Trigger}.
     *
     * @param request  the request.
     * @param response the response, not committed yet.
     * @return {@code null}: the response is complete.
     */
    public static String accessDeniedAdmin(final HttpServletRequest request, final HttpServletResponse response) {
        if (PageRequests.isHtmx(request)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setHeader(HX_TRIGGER, Notice.ACCESS_DENIED_ADMIN.trigger());
            return null;
        }
        String path = LastPage.withNotice(request, Notice.ACCESS_DENIED_ADMIN)
                .orElse(Notice.ACCESS_DENIED_ADMIN.path());
        send(request, response, Notice.ACCESS_DENIED_ADMIN, path, HttpStatus.FORBIDDEN);
        return null;
    }

    private static void send(final HttpServletRequest request, final HttpServletResponse response,
                             final Notice notice, final String path, final HttpStatus status) {
        String target = request.getContextPath() + path;
        log.debug("Page request redirected with a notification. path={}, notice={}, home={}", request.getRequestURI(),
                notice.code(), path.equals(notice.path()));
        if (PageRequests.isHtmx(request)) {
            response.setStatus(status.value());
            response.setHeader(HX_REDIRECT, target);
        } else {
            response.setStatus(HttpStatus.SEE_OTHER.value());
            response.setHeader(HttpHeaders.LOCATION, target);
        }
    }
}
