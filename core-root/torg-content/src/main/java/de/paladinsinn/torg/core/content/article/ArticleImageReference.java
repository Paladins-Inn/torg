/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * An image reference of an article: the URL of a Markdown image split into scheme and the rest, for example
 * {@code faction:delphi-council:logo} into {@code faction} and {@code delphi-council:logo}.
 *
 * @param scheme the scheme in lower case, without the colon.
 * @param path   the part after the first colon; never {@code null}, may be empty.
 */
public record ArticleImageReference(String scheme, String path) {
    /** A URL scheme as RFC 3986 defines it. */
    private static final Pattern SCHEME_PATTERN = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*");

    /**
     * @param url the URL of the Markdown image.
     * @return the reference; empty if the URL has no scheme, for example a relative path.
     */
    public static Optional<ArticleImageReference> parse(final String url) {
        if (url == null) {
            return Optional.empty();
        }
        int colon = url.indexOf(':');
        if (colon <= 0 || !SCHEME_PATTERN.matcher(url.substring(0, colon)).matches()) {
            return Optional.empty();
        }
        return Optional.of(new ArticleImageReference(url.substring(0, colon).toLowerCase(Locale.ROOT),
                url.substring(colon + 1)));
    }
}
