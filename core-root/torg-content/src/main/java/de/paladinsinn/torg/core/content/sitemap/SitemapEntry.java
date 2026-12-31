/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A page of the sitemap (ADR-069). The entry holds a path relative to the context path, never an absolute URL: the
 * controller adds the public base URL of the application when it writes the sitemap, so the cache holds no host
 * name of a request.
 *
 * @param path         the path below the context path, with its query, for example {@code /spells/fireball}. It
 *                     starts with exactly one {@code /} and holds no white space and no control character.
 * @param lastModified the time of the last change of the page, {@code null} if unknown.
 * @param alternates   the language versions of the page, empty if it has none.
 */
public record SitemapEntry(String path, Instant lastModified, List<SitemapAlternate> alternates) {
    /**
     * Checks the path and copies the alternates.
     *
     * @param path         the path.
     * @param lastModified the time of the last change, may be {@code null}.
     * @param alternates   the language versions, may be {@code null}.
     */
    public SitemapEntry {
        path = checkedPath(path);
        alternates = alternates == null ? List.of() : List.copyOf(alternates);
    }

    /**
     * @param path the path below the context path.
     * @return an entry without a time of the last change and without language versions.
     */
    public static SitemapEntry of(final String path) {
        return new SitemapEntry(path, null, List.of());
    }

    /**
     * @param path         the path below the context path.
     * @param lastModified the time of the last change, may be {@code null}.
     * @return an entry without language versions.
     */
    public static SitemapEntry of(final String path, final Instant lastModified) {
        return new SitemapEntry(path, lastModified, List.of());
    }

    /**
     * Checks a relative path of the sitemap: it starts with one {@code /}, and it holds neither white space nor a
     * control character, so it can never name another host.
     *
     * @param path the path.
     * @return the path.
     */
    static String checkedPath(final String path) {
        Objects.requireNonNull(path, "path");
        if (!path.startsWith("/") || path.startsWith("//") || path.startsWith("/\\")) {
            throw new IllegalArgumentException("A sitemap path must start with one slash: " + path);
        }
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                throw new IllegalArgumentException("A sitemap path must not contain white space: " + path);
            }
        }
        return path;
    }
}
