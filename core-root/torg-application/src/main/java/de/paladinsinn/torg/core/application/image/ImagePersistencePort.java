/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;

import java.util.Optional;
import java.util.UUID;

/** Driven port: persistence of images. */
public interface ImagePersistencePort {
    Image save(Image image);

    Optional<Image> findById(UUID id);

    /**
     * Reads the size and the framing of an image. An adapter SHOULD not load the binary data.
     *
     * @param id the image.
     * @return the image with {@code id}, {@code width}, {@code height}, and {@code framing}; the other values MAY be
     *         missing.
     */
    default Optional<Image> findDetails(final UUID id) {
        return findById(id);
    }

    void deleteById(UUID id);

    /**
     * Gives every image of an owner another owner (ADR-042, ADR-064).
     *
     * @param owner       the name of the owner, compared exactly.
     * @param replacement the new name.
     * @return the number of changed images.
     */
    int replaceOwner(String owner, String replacement);
}
