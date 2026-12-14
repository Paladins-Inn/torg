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

    void deleteById(UUID id);
}
