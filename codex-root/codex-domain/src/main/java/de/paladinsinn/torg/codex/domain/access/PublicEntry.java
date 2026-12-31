/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import java.util.UUID;

/**
 * The part of a catalog entry that may leave the Torg Codex (ADR-003, ADR-019): an explicit allow-list record per
 * catalog area. Every value of such a record is what an anonymous reader sees; a value that is hidden from that reader is
 * {@code null}.
 */
public interface PublicEntry {

    /**
     * Returns the stable id of the entry.
     *
     * @return the id
     */
    UUID id();

    /**
     * Returns the slug of the entry. For the product-bound areas it is the base of the reader slug; the reader address
     * adds a suffix if two entries share the base, and it also accepts the id in place of the slug.
     *
     * @return the slug
     */
    String slug();

    /**
     * Returns the name of the entry.
     *
     * @return the name
     */
    String name();
}
