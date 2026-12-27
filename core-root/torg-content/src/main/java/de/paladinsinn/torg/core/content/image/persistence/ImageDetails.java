/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import java.util.UUID;

/** The projection of {@link ImageEntity} without the binary data: the size and the framing (ADR-042). */
public interface ImageDetails {
    UUID getId();

    Integer getWidth();

    Integer getHeight();

    String getFramingMode();

    Double getFocalX();

    Double getFocalY();

    Double getCropX();

    Double getCropY();

    Double getCropWidth();

    Double getCropHeight();
}
