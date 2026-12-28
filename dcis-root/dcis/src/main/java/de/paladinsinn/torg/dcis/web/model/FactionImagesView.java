/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

import java.util.List;

/**
 * The images of a faction on its detail page (ADR-042, ADR-043). The source URL of an imported image is shown as text
 * only, never as a link or an image source, so the browser never contacts the other website.
 *
 * @param images  the images the faction has.
 * @param canEdit whether the viewer changes the images ({@code ORGA}, {@code ADMIN}).
 * @param editUrl the image form.
 */
public record FactionImagesView(List<Shown> images, boolean canEdit, String editUrl) {
    /**
     * One image.
     *
     * @param legend    the localized name of the image.
     * @param src       the image URL below the context path.
     * @param alt       the alternative text; empty if none is given.
     * @param sourceUrl the URL of an imported image, only for {@code ORGA} and {@code ADMIN}; {@code null} for an upload
     *                  and for every other viewer.
     * @param image     the image with its framing for the symbol image (ADR-042); {@code null} for a logo and a favicon,
     *                  which show whole.
     */
    public record Shown(String legend, String src, String alt, String sourceUrl, FramedImage image) {
    }
}
