/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.net.URI;
import java.nio.ByteBuffer;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The rules of the images of a faction (ADR-042, ADR-043) that do not depend on the shared image function: the length
 * of the alternative text, the form of an import URL, and the shape of the favicon. Type and size of an image are the
 * rules of the image function ({@code ImagePolicy}).
 */
public class FactionImagePolicy {
    /** Maximum length of an alternative text. */
    public static final int ALT_MAX_LENGTH = 250;
    /** Maximum length of the URL of an image import. */
    public static final int SOURCE_URL_MAX_LENGTH = 2000;

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] IHDR = {'I', 'H', 'D', 'R'};
    /** Signature (8), chunk length (4), chunk type (4), width (4), height (4). */
    private static final int IHDR_END = 24;
    private static final int IHDR_TYPE = 12;
    private static final int WIDTH = 16;
    private static final int HEIGHT = 20;

    /**
     * @param field the field of the alternative text.
     * @param alt   the alternative text, may be {@code null}.
     * @return the violation {@link Violation#LENGTH} if the text is too long; empty otherwise.
     */
    public List<Violation> violationsOfAlt(final String field, final String alt) {
        return alt != null && alt.strip().length() > ALT_MAX_LENGTH
                ? List.of(Violation.of(field, Violation.LENGTH, 0, ALT_MAX_LENGTH)) : List.of();
    }

    /**
     * Checks the form of an import URL before any connection is made: an absolute https URL with a host, without user
     * information, and not longer than {@link #SOURCE_URL_MAX_LENGTH}. Whether the host is a public server decides the
     * adapter that loads the image.
     *
     * @param field the field of the URL.
     * @param url   the URL.
     * @return the violations; empty if the URL may be loaded.
     */
    public List<Violation> violationsOfSourceUrl(final String field, final String url) {
        List<Violation> result = new ArrayList<>();
        if (url == null || url.isBlank()) {
            result.add(Violation.of(field, Violation.REQUIRED));
            return result;
        }
        if (url.length() > SOURCE_URL_MAX_LENGTH) {
            result.add(Violation.of(field, Violation.LENGTH, 0, SOURCE_URL_MAX_LENGTH));
            return result;
        }
        if (!isHttpsUrl(url)) {
            result.add(Violation.of(field, Violation.IMAGE_IMPORT_FORBIDDEN, displayed(url)));
        }
        return result;
    }

    /**
     * The form of an import URL that the faction stores and shows: scheme, host, port, and path. User information,
     * query, and fragment are dropped, because they may carry credentials or tokens.
     *
     * @param url the URL of an import.
     * @return the URL without user information, query, and fragment; {@code null} for a missing or invalid URL or one
     *         without host.
     */
    public static String sourceOf(final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            URI uri = new URI(url.strip());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }
            // A URI with a host is hierarchical, so its raw path is never null (it is empty for "https://host").
            return uri.getScheme().toLowerCase(Locale.ROOT) + "://" + uri.getHost()
                    + (uri.getPort() < 0 ? "" : ":" + uri.getPort()) + uri.getRawPath();
        } catch (URISyntaxException e) {
            return null;
        }
    }

    /**
     * @param url the URL of an import.
     * @return the form of the URL that a violation may show and a log may contain: {@link #sourceOf(String)}, or an
     *         empty text for an invalid URL.
     */
    public static String displayed(final String url) {
        String source = sourceOf(url);
        return source == null ? "" : source;
    }

    /**
     * @param data the image, already accepted by the image function.
     * @return {@code true} if the image is a PNG image whose width equals its height.
     */
    public boolean isSquarePng(final byte[] data) {
        if (data == null || data.length < IHDR_END || !startsWith(data, 0, PNG) || !startsWith(data, IHDR_TYPE, IHDR)) {
            return false;
        }
        int width = readInt(data, WIDTH);
        return width > 0 && width == readInt(data, HEIGHT);
    }

    private static boolean isHttpsUrl(final String url) {
        try {
            URI uri = new URI(url);
            return uri.isAbsolute() && "https".equals(uri.getScheme().toLowerCase(Locale.ROOT))
                    && uri.getHost() != null && uri.getRawUserInfo() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static int readInt(final byte[] data, final int offset) {
        // PNG stores its numbers big-endian, the default order of a byte buffer.
        return ByteBuffer.wrap(data).getInt(offset);
    }

    private static boolean startsWith(final byte[] data, final int offset, final byte[] prefix) {
        for (int i = 0; i < prefix.length; i++) {
            if (data[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
