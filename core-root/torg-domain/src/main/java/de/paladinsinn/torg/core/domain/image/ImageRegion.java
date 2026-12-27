/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

/**
 * A region of an image that a use shows (ADR-042), relative to the size of the image.
 *
 * @param x      the left edge, {@code 0..1}.
 * @param y      the top edge, {@code 0..1}.
 * @param width  the width, {@code 0..1}.
 * @param height the height, {@code 0..1}.
 */
public record ImageRegion(double x, double y, double width, double height) {
}
