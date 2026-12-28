/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import java.util.UUID;

/**
 * An image of a page (ADR-042): a stored image with its framing, or an external image without one. A page creates it
 * with {@link FramedImages#of(String, UUID)}; a template asks for the rendition of its use.
 *
 * @param src  the address of the image as the browser loads it.
 * @param id   the id of the stored image; {@code null} for an external image.
 * @param page the images of the page, which read the framings together.
 */
public record FramedImage(String src, UUID id, FramedImages page) {
    /**
     * @param aspect the aspect ratio of the use, width by height, {@code > 0}.
     * @return the styles for {@code torg/images/framedImage.jte}; {@code null} for an image without framing: an external
     *         image, or one that is not stored any more. The template shows such an image as it is.
     */
    public ImageRendition rendition(final double aspect) {
        return id == null ? null : page.rendition(id, aspect);
    }
}
