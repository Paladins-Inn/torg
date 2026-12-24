/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

/**
 * JPA embeddable of one image of a faction (ADR-042, ADR-043): the id of the copy in the shared image function, the
 * source URL of an imported image, and the alternative text. The faction maps it three times with prefixed column
 * names ({@code logo_}, {@code favicon_}, {@code symbol_}); all columns {@code NULL} mean no image.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
@ToString
public class FactionImageColumns {
    /** The id of the image in the shared image function. */
    @Column(name = "image_id")
    private UUID imageId;

    /** The https URL from which the image was imported; {@code NULL} for an upload. */
    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    /** The alternative text of the image. */
    @Column(name = "alt", length = 250)
    private String alt;
}
