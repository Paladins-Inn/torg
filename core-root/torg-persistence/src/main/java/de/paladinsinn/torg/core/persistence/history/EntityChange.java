/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import java.util.Set;

/**
 * What a revision did to an object, with the entity before and after it (ADR-066). It serves an application whose access
 * rules need the whole object. The entities are read-only copies, and their collections load only within the transaction.
 *
 * @param revision      the revision.
 * @param previousKnown whether the state before the change is known.
 * @param fields        the names of the changed fields; every audited field for a new or removed object.
 * @param before        the entity before the revision; {@code null} for a new object or an unknown state.
 * @param after         the entity after the revision; {@code null} for a removed object.
 * @param <T>           the audited entity.
 */
public record EntityChange<T>(ObjectRevision revision, boolean previousKnown, Set<String> fields, T before, T after) {
    /** Copies the names. */
    public EntityChange {
        fields = Set.copyOf(fields);
    }
}
