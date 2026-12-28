/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.Arrays;
import java.util.Locale;

/**
 * The views of a category page (ADR-065).
 */
public enum CategoryLayout {
    /** The tiles of the main page. */
    TILES("bi-grid-3x3-gap"),
    /** A list of the headlines. */
    LIST("bi-list"),
    /** The calendar of a month. */
    CALENDAR("bi-calendar3");

    private final String icon;

    CategoryLayout(final String icon) {
        this.icon = icon;
    }

    /**
     * @param value the value of the query parameter; may be {@code null}.
     * @return the view; the tiles for an unknown or missing value.
     */
    static CategoryLayout of(final String value) {
        return Arrays.stream(values()).filter(layout -> layout.value().equals(value)).findFirst().orElse(TILES);
    }

    /**
     * @return the value of the query parameter and the end of the message key, for example {@code tiles}.
     */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the class of the icon.
     */
    public String icon() {
        return icon;
    }
}
