/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Detects requests that a browser sends on behalf of another site. Requests without CSRF token (the faction selection,
 * ADR-043) use it instead: a request is cross-site if its {@code Sec-Fetch-Site} header says so, or if its
 * {@code Origin} header names another host than the request. Requests with neither header (command line clients,
 * old browsers) are not cross-site. The host of the request includes the {@code X-Forwarded-*} headers, because the
 * forwarded header filter of the application (strategy {@code framework}) already applied them.
 */
public final class CrossSiteRequests {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private CrossSiteRequests() {
    }

    /** The fetch metadata header of the browser. */
    static final String SEC_FETCH_SITE = "Sec-Fetch-Site";

    /**
     * @param request the request.
     * @return {@code true} if a browser sent the request on behalf of another site.
     */
    public static boolean isCrossSite(final HttpServletRequest request) {
        if ("cross-site".equalsIgnoreCase(request.getHeader(SEC_FETCH_SITE))) {
            return true;
        }
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        return origin != null && !hostOf(origin).equals(request.getServerName().toLowerCase(Locale.ROOT));
    }

    /**
     * @param origin the value of the {@code Origin} header.
     * @return the host in lower case; empty for {@code null} origins and malformed values.
     */
    private static String hostOf(final String origin) {
        try {
            String host = new URI(origin).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (URISyntaxException malformed) {
            return "";
        }
    }
}
