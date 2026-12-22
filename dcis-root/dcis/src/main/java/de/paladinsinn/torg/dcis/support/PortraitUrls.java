/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

/**
 * Converts portrait URLs between their stored, context-free form ({@code /images/<uuid>}) and the form the clients
 * see, which carries the context path of the application. External {@code https://} URLs are never touched.
 */
public final class PortraitUrls {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private PortraitUrls() {
    }

    private static final String IMAGES = "/images/";

    /**
     * @param url         the stored portrait URL, may be {@code null}.
     * @param contextPath the context path of the request ({@code ""} for the root context).
     * @return the URL as clients must use it.
     */
    public static String resolve(final String url, final String contextPath) {
        if (url != null && url.startsWith(IMAGES)) {
            return contextPath + url;
        }
        return url;
    }

    /**
     * @param url         the portrait URL as submitted by a client, may be {@code null}.
     * @param contextPath the context path of the request.
     * @return the URL in its stored, context-free form.
     */
    public static String relativize(final String url, final String contextPath) {
        if (url != null && !contextPath.isEmpty() && url.startsWith(contextPath + IMAGES)) {
            return url.substring(contextPath.length());
        }
        return url;
    }
}
