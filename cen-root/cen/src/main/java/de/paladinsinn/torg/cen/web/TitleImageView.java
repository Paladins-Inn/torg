/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.content.image.web.ImageRendition;

/**
 * The title image of a teaser or a detail page (ADR-042, ADR-065): the region of its focal point or frame in the aspect
 * ratio of the pages.
 *
 * @param src       the URL of the image.
 * @param alt       the alternative text in the language of the variant; empty for a decorative image.
 * @param rendition the styles that show the region of the framing.
 */
public record TitleImageView(String src, String alt, ImageRendition rendition) {
}
