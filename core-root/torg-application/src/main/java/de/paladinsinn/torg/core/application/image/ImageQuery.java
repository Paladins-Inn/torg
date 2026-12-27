/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;

import java.util.Optional;
import java.util.UUID;

/** Driving port: reads stored images. */
public interface ImageQuery {
    Optional<Image> findById(UUID id);

    /**
     * The size and the framing of an image without its binary data, for a page that only frames the image (ADR-042).
     *
     * @param id the image.
     * @return the image with {@code id}, {@code width}, {@code height}, and {@code framing}; the other values MAY be
     *         missing.
     */
    default Optional<Image> findDetails(final UUID id) {
        return findById(id);
    }
}
