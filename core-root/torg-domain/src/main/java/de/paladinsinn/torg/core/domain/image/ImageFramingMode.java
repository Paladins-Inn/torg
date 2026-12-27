/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

/** The mode of the framing of an image (ADR-042). */
public enum ImageFramingMode {
    /** A use cuts the image around the focal point; the default. */
    FOCAL_POINT,
    /** A use shows the frame, widened to the aspect ratio of the use. */
    FRAME
}
