/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

/** JPA entity of the {@code torg_image} table (ADR-042); the binary content is a PostgreSQL {@code bytea}. */
@Entity
@Table(name = "torg_image")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ImageEntity {
    private static final int CONTENT_TYPE_LENGTH = 64;
    private static final int SHA256_LENGTH = 64;
    private static final int FRAMING_MODE_LENGTH = 16;

    @Id
    @EqualsAndHashCode.Include
    private UUID id;

    /** The owner: the ID of a user profile as text (ADR-042). The column keeps its name from the time of the user names. */
    @Column(name = "owner_name", nullable = false)
    private String owner;

    @Column(name = "content_type", nullable = false, length = CONTENT_TYPE_LENGTH)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long size;

    @Column(name = "sha256", nullable = false, length = SHA256_LENGTH)
    private String sha256;

    @Column(name = "created", nullable = false)
    private OffsetDateTime created;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "data", nullable = false)
    private byte[] data;

    /** The width in pixels; {@code null} for images stored before it was read. */
    @Column(name = "width")
    private Integer width;

    /** The height in pixels; {@code null} for images stored before it was read. */
    @Column(name = "height")
    private Integer height;

    /** The mode of the framing ({@code FOCAL_POINT} or {@code FRAME}); {@code null} for no framing. */
    @Column(name = "framing_mode", length = FRAMING_MODE_LENGTH)
    private String framingMode;

    /** The focal point, relative to the image ({@code 0..1}). */
    @Column(name = "focal_x")
    private Double focalX;

    @Column(name = "focal_y")
    private Double focalY;

    /** The frame, relative to the image ({@code 0..1}); {@code null} for no frame. */
    @Column(name = "crop_x")
    private Double cropX;

    @Column(name = "crop_y")
    private Double cropY;

    @Column(name = "crop_width")
    private Double cropWidth;

    @Column(name = "crop_height")
    private Double cropHeight;
}
