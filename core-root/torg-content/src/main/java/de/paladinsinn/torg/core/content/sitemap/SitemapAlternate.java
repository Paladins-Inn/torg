/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A language version of a page in the sitemap (ADR-069): a {@code xhtml:link} with {@code rel="alternate"}.
 *
 * @param language the language tag, for example {@code de}, or {@code x-default} for the version of a reader whose
 *                 language has none.
 * @param path     the path of the version below the context path, with its query, for example
 *                 {@code /articles/imprint?lang=de}.
 */
public record SitemapAlternate(String language, String path) {
    /** The language tag of the version for every other language. */
    public static final String X_DEFAULT = "x-default";

    private static final Pattern LANGUAGE = Pattern.compile("x-default|[a-z]{2,3}(-[A-Za-z0-9]{2,8}){0,2}");

    /**
     * Checks the language tag and the path.
     *
     * @param language the language tag.
     * @param path     the path.
     */
    public SitemapAlternate {
        Objects.requireNonNull(language, "language");
        if (!LANGUAGE.matcher(language).matches()) {
            throw new IllegalArgumentException("Invalid language tag of a sitemap alternate: " + language);
        }
        path = SitemapEntry.checkedPath(path);
    }
}
