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
     * Gives every image of an owner another owner: {@link ImageCaller#NOBODY} before the purge of a user profile
     * (ADR-064). The method checks no caller: only the application itself calls it, never for a request of a user.
     *
     * @param owner       the stored owner, compared exactly.
     * @param replacement the new owner.
     * @return the number of changed images.
     */
    int replaceOwner(String owner, String replacement);

    /**
     * Gives one image another owner if the given user owns it, for example the portrait of a data object that gets
     * another owner (ADR-042). An image of another user and a missing image stay as they are; a privileged role does
     * not count. The method checks no permission: only the application itself calls it, never for a request of a user
     * for an image.
     *
     * @param id       the image.
     * @param owner    the user who must own the image.
     * @param newOwner the ID of the user profile of the new owner as text.
     * @return whether the image has the new owner now.
     */
    boolean handOver(UUID id, ImageCaller owner, String newOwner);
}
