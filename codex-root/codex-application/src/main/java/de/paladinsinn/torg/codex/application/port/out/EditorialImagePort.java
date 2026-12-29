/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.Optional;
import java.util.UUID;

/** Driven port to the images of the shared image function (ADR-042) that an entry refers to by their id. */
@FunctionalInterface
public interface EditorialImagePort {
    /** No image function: no image exists. */
    EditorialImagePort NONE = image -> Optional.empty();

    /**
     * The properties of a stored image that the editorial rules check.
     *
     * @param contentType the media type, computed from the content
     * @param width       the width in pixels, or {@code null} if unknown
     * @param height      the height in pixels, or {@code null} if unknown
     */
    record StoredImage(String contentType, Integer width, Integer height) {
        /**
         * Tells whether the image is a square PNG image, the form of a favicon.
         *
         * @return {@code true} for a PNG image with a known and equal width and height
         */
        public boolean squarePng() {
            return "image/png".equals(contentType) && width != null && width.equals(height);
        }
    }

    /**
     * Finds a stored image.
     *
     * @param image the id of the image
     * @return the properties of the image, or empty if it does not exist
     */
    Optional<StoredImage> find(UUID image);
}
