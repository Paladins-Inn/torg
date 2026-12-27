/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;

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

    /**
     * Sets the framing of an image (ADR-042). The image itself stays unchanged. A missing image is a no-op.
     *
     * @param id      the image.
     * @param framing the framing; {@code null} removes it, which counts as the centre.
     * @param caller  the user.
     * @throws ImageAccessDeniedException if the caller is neither the owner nor privileged
     */
    void frame(UUID id, ImageFraming framing, ImageCaller caller);

    /**
     * Gives every image of an owner another owner, for example a pseudonym before the purge of a user profile
     * (ADR-064). The method checks no caller: only the application itself calls it, never for a request of a user.
     *
     * @param owner       the name of the owner, compared exactly.
     * @param replacement the new name.
     * @return the number of changed images.
     */
    int replaceOwner(String owner, String replacement);
}
