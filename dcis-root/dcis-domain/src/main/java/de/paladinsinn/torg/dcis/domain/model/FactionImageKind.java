/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * The three images of a faction (ADR-043): the logo replaces the cosm logo in the brand of the DCIS, the favicon
 * replaces the icon of the browser tab, and the large symbol image illustrates articles, for example the home page.
 */
public enum FactionImageKind {
    /** The logo, shown in the brand next to the system name. */
    LOGO("logo"),
    /** The favicon, a square PNG image, shown by the browser in the tab. */
    FAVICON("favicon"),
    /** The large symbol image, shown in articles through {@code ![Alt](faction:symbol)}. */
    SYMBOL("symbol");

    private final String slug;

    FactionImageKind(final String slug) {
        this.slug = slug;
    }

    /**
     * @return the slug of the kind, used in URLs, field names, and article references.
     */
    public String getSlug() {
        return slug;
    }

    /**
     * @param slug the slug of the kind, for example {@code logo}.
     * @return the kind; empty for an unknown slug.
     */
    public static Optional<FactionImageKind> ofSlug(final String slug) {
        return Arrays.stream(values()).filter(kind -> kind.slug.equals(slug)).findFirst();
    }
}
