/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.List;
import java.util.UUID;

/**
 * A catalog entry embedding references to entries of another catalog area (ADR-019).
 *
 * <p>Restricted reads remove references to entries the caller may not read, keeping the order of
 * the remaining references.
 *
 * @param <SELF> the implementing type, returned by {@link #withReferencedEntries(List)}
 */
public interface ReferencesEntries<SELF extends ReferencesEntries<SELF>> {

    /**
     * Returns the catalog area of the referenced entries.
     *
     * @return the referenced area
     */
    EntityType referencedType();

    /**
     * Returns the ids of the referenced entries in their original order.
     *
     * @return the referenced ids; empty if there are none
     */
    List<UUID> referencedEntries();

    /**
     * Returns a copy of this entry with the given references and every other field unchanged.
     *
     * @param referencedEntries the references of the copy
     * @return the copy
     */
    SELF withReferencedEntries(List<UUID> referencedEntries);
}
