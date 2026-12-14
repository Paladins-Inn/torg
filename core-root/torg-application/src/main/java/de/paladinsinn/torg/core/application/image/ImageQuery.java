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
}
