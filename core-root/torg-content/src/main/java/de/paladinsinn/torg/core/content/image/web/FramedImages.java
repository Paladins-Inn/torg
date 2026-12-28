/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.domain.image.Image;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The images of one page (ADR-042). The view models collect them with {@link #of(String, UUID)}. The first rendition
 * reads the size and the framing of all collected images together ({@link ImageQuery#findAllDetails}), so a list of
 * images needs one query, not one for each image.
 *
 * <p>An instance belongs to one request and is not thread-safe.</p>
 */
public final class FramedImages {
    private final ImageQuery images;
    private final Set<UUID> pending = new LinkedHashSet<>();
    private final Map<UUID, Image> found = new HashMap<>();

    /**
     * @param images the read use case of the images.
     */
    public FramedImages(final ImageQuery images) {
        this.images = Objects.requireNonNull(images, "images");
    }

    /**
     * Adds an image to the page.
     *
     * @param src the address of the image as the browser loads it; {@code null} for no image.
     * @param id  the id of the stored image; {@code null} for an external image, which has no framing.
     * @return the image; {@code null} without an address.
     */
    public FramedImage of(final String src, final UUID id) {
        if (src == null) {
            return null;
        }
        if (id != null && !found.containsKey(id)) {
            pending.add(id);
        }
        return new FramedImage(src, id, this);
    }

    /** The styles of a stored image; {@code null} if the image is not stored any more. */
    ImageRendition rendition(final UUID id, final double aspect) {
        if (!pending.isEmpty()) {
            images.findAllDetails(List.copyOf(pending)).forEach(image -> found.put(image.getId(), image));
            pending.clear();
        }
        Image image = found.get(id);
        return image == null ? null : ImageRendition.of(image, aspect);
    }
}
