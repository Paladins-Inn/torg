/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A stored image (ADR-042). The content type, size and checksum are computed by the use case, never taken from the
 * client. Identity is the {@code id}; the binary {@code data} is excluded from {@link #toString()}.
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
public class Image {
    private final UUID id;
    /** The ID of the user profile that uploaded the image as text, or a marker for an image that nobody owns. */
    private final String owner;
    private final String contentType;
    private final long size;
    private final String sha256;
    private final OffsetDateTime created;
    private final byte[] data;
    /** The width in pixels, read from the header; {@code null} for images stored before it was read. */
    private final Integer width;
    /** The height in pixels, read from the header; {@code null} for images stored before it was read. */
    private final Integer height;
    /** The framing of the uses; {@code null} for none, which counts as {@link ImageFraming#CENTRE}. */
    private final ImageFraming framing;

    @Override
    public String toString() {
        return "Image(id=" + id + ", owner=" + owner + ", contentType=" + contentType + ", size=" + size
                + ", sha256=" + sha256 + ", created=" + created + ", width=" + width + ", height=" + height
                + ", framing=" + framing + ")";
    }
}
