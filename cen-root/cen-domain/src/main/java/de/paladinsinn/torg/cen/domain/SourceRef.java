/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * The key of a source object: its kind and its id in the DCIS (ADR-065).
 *
 * @param kind the kind of the object.
 * @param id   the id of the object in the DCIS.
 */
public record SourceRef(SourceKind kind, UUID id) {
    /**
     * Checks the mandatory parts.
     *
     * @param kind the kind of the object.
     * @param id   the id of the object in the DCIS.
     */
    public SourceRef {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
    }
}
