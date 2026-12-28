/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;

import java.util.Collection;
import java.util.List;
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

    /**
     * The size and the framing of several images at once, for a page with many images (ADR-042).
     *
     * @param ids the images.
     * @return the stored images in any order, each like the answer of {@link #findDetails(UUID)}; a missing image is
     *         left out.
     */
    default List<Image> findAllDetails(final Collection<UUID> ids) {
        return ids.stream().map(this::findDetails).flatMap(Optional::stream).toList();
    }
}
