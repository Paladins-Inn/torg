/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Converts between the domain {@link Image} and the {@link ImageEntity} (ADR-014). The framing is stored in flat
 * columns; a row without a mode has no framing.
 */
@Mapper(componentModel = "spring")
public interface ImageEntityMapper {
    @Mapping(target = "framing", expression = "java(framing(entity))")
    Image toDomain(ImageEntity entity);

    @Mapping(target = "framingMode", source = "framing.mode")
    @Mapping(target = "focalX", source = "framing.focalX")
    @Mapping(target = "focalY", source = "framing.focalY")
    @Mapping(target = "cropX", source = "framing.cropX")
    @Mapping(target = "cropY", source = "framing.cropY")
    @Mapping(target = "cropWidth", source = "framing.cropWidth")
    @Mapping(target = "cropHeight", source = "framing.cropHeight")
    ImageEntity toEntity(Image image);

    /**
     * @param details the size and the framing of a row.
     * @return a detached entity with these values only.
     */
    @Mapping(target = "owner", ignore = true)
    @Mapping(target = "contentType", ignore = true)
    @Mapping(target = "size", ignore = true)
    @Mapping(target = "sha256", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "data", ignore = true)
    ImageEntity fromDetails(ImageDetails details);

    /**
     * @param entity the row.
     * @return the framing of the row; {@code null} without a mode. The stored values are taken as they are, because
     *         only checked framings are stored.
     */
    default ImageFraming framing(final ImageEntity entity) {
        if (entity.getFramingMode() == null) {
            return null;
        }
        return new ImageFraming(ImageFramingMode.valueOf(entity.getFramingMode()),
                entity.getFocalX() == null ? ImageFraming.CENTRE.focalX() : entity.getFocalX(),
                entity.getFocalY() == null ? ImageFraming.CENTRE.focalY() : entity.getFocalY(),
                entity.getCropX(), entity.getCropY(), entity.getCropWidth(), entity.getCropHeight());
    }
}
