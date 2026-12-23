/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.Notice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The page that a request came from, named by its {@code Referer} header: the target of a page that does not exist
 * (ADR-043). The header comes from the browser and is not trusted. It counts only if all of the following hold:
 * <ul>
 *     <li>It is an absolute {@code http} or {@code https} URL without user information.</li>
 *     <li>It has the scheme, the host, and the port of the request, so it is a page of this site.</li>
 *     <li>Its path is below the context path ({@link PageSupport#localPath}) and is a page of the UI
 *         ({@link PageRequests#isPagePath}).</li>
 *     <li>Its path is not the path of the request itself, which would lead back to the same answer.</li>
 * </ul>
 * The result is a path below the context path, never an absolute URL, so it cannot lead to another site. The query
 * of the last page stays; a {@code notice} parameter in it is replaced by the new notification, never repeated.
 */
final class LastPage {
    private static final int HTTP_PORT = 80;
    private static final int HTTPS_PORT = 443;

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private LastPage() {
    }

    /**
     * @param request the request.
     * @param notice  the notification that the last page shows.
     * @return the path of the last page below the context path, with the notification; empty if the request names
     *         no last page that counts.
     */
    static Optional<String> withNotice(final HttpServletRequest request, final Notice notice) {
        return referer(request)
                .filter(uri -> sameOrigin(uri, request))
                .flatMap(uri -> page(uri, request).map(path -> path + query(uri.getRawQuery(), notice)));
    }

    private static Optional<URI> referer(final HttpServletRequest request) {
        String referer = request.getHeader(HttpHeaders.REFERER);
        if (referer == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new URI(referer).normalize());
        } catch (URISyntaxException invalid) {
            return Optional.empty();
        }
    }

    private static boolean sameOrigin(final URI uri, final HttpServletRequest request) {
        String scheme = uri.getScheme();
        return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                && scheme.equalsIgnoreCase(request.getScheme())
                && uri.getRawUserInfo() == null
                && request.getServerName().equalsIgnoreCase(uri.getHost())
                && port(uri) == request.getServerPort();
    }

    private static int port(final URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? HTTPS_PORT : HTTP_PORT;
    }

    private static Optional<String> page(final URI uri, final HttpServletRequest request) {
        String raw = uri.getRawPath();
        // A path that is no path of this application falls back to null.
        String path = PageSupport.localPath(request, raw, null);
        if (path == null || raw.equals(request.getRequestURI()) || !PageRequests.isPagePath(path)) {
            return Optional.empty();
        }
        return Optional.of(path);
    }

    private static String query(final String rawQuery, final Notice notice) {
        String kept = rawQuery == null ? "" : Arrays.stream(rawQuery.split("&"))
                .filter(parameter -> !parameter.isEmpty() && !isNotice(parameter))
                .collect(Collectors.joining("&"));
        return "?" + (kept.isEmpty() ? "" : kept + "&") + Notice.PARAMETER + "=" + notice.code();
    }

    private static boolean isNotice(final String parameter) {
        int end = parameter.indexOf('=');
        String name = end < 0 ? parameter : parameter.substring(0, end);
        return Notice.PARAMETER.equals(URLDecoder.decode(name, StandardCharsets.UTF_8));
    }
}
