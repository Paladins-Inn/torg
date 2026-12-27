/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.util.UUID;

/**
 * The key of a source copy: the kind and the DCIS id (ADR-065).
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@ToString
public class SourceKey implements Serializable {
    /** The name of the {@code SourceKind}. */
    @Column(name = "kind", length = 32, nullable = false)
    private String kind;

    /** The id of the object in the DCIS. */
    @Column(name = "source_id", nullable = false)
    private UUID sourceId;
}
