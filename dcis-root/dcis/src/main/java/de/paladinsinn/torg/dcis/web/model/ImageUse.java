/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The uses of a framed image on the pages of the DCIS (ADR-042) with their aspect ratios. Each use shows the region of
 * the focal point or the frame of the image; the style sheet gives an external image, which has no framing, a box of
 * the same aspect ratio. A logo and a favicon are no uses: the pages always show them whole.
 */
public enum ImageUse {
    /** The portrait on a tile of an operative or a participant. */
    PORTRAIT_TILE(4.0 / 3),
    /** The portrait on the detail page of an operative. */
    PORTRAIT(3.0 / 4),
    /** The title image on a tile of a mission, a report, a note to operatives, or a decision point. */
    TILE(16.0 / 9),
    /** The title image on the detail page of a mission, a report, a note to operatives, or a decision point. */
    TITLE(16.0 / 9),
    /** The symbol image on the detail page of a faction. */
    SYMBOL(16.0 / 9);

    private final double aspect;

    // Explicit constructor: the constants of the enum call it.
    ImageUse(final double aspect) {
        this.aspect = aspect;
    }

    /** @return the aspect ratio, width by height. */
    public double aspect() {
        return aspect;
    }
}
