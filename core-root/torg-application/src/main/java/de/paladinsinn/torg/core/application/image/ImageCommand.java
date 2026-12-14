/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;

import java.util.UUID;

/** Driving port: changes to stored images. */
public interface ImageCommand {
    /**
     * Stores a new image owned by the caller.
     *
     * @throws InvalidImageException if the data is empty, too large or not a supported image type
     */
    Image upload(byte[] data, ImageCaller caller);

    /**
     * Deletes an image. A missing image is a no-op.
     *
     * @throws ImageAccessDeniedException if the caller is neither the owner nor privileged
     */
    void delete(UUID id, ImageCaller caller);
}
