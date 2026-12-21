/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import de.paladinsinn.torg.core.domain.image.Image;
import org.mapstruct.Mapper;

/** Converts between the domain {@link Image} and the {@link ImageEntity} (ADR-014). */
@Mapper(componentModel = "spring")
public interface ImageEntityMapper {
    Image toDomain(ImageEntity entity);

    ImageEntity toEntity(Image image);
}
