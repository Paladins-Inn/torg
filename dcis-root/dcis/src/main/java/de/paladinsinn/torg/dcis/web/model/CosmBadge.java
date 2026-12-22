/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.Set;

/**
 * A cosm shown as a badge with the logo and the colour of the cosm. This record is the one place that maps a cosm slug
 * to its CSS class; the rules are in {@code static/themes/dcis/dcis.css}. A cosm without a logo gets the neutral badge.
 *
 * @param label    the localised cosm name, always shown as text.
 * @param cssClass the CSS classes of the badge.
 */
public record CosmBadge(String label, String cssClass) {
    /** The slugs of the cosms that have a logo and a colour in the theme. */
    static final Set<String> KNOWN = Set.of("aysle", "core-earth", "cyberpapacy", "living-land", "nile-empire",
            "orrorsh", "pan-pacifica", "tharkold");

    private static final String BASE = "badge badge-cosm ";

    /**
     * @param slug the cosm slug, may be {@code null}.
     * @return the file name of the logo of the cosm, {@code null} if the cosm has none.
     */
    public static String logoFile(final String slug) {
        return slug != null && KNOWN.contains(slug) ? "cosm_" + slug.replace('-', '_') + ".webp" : null;
    }

    /**
     * @param slug  the cosm slug, may be {@code null}.
     * @param label the localised cosm name.
     * @return the badge; unknown cosms get the neutral badge without a logo.
     */
    public static CosmBadge of(final String slug, final String label) {
        return new CosmBadge(label, BASE + (slug != null && KNOWN.contains(slug)
                ? "badge-cosm-" + slug : "badge-cosm-unknown"));
    }
}
