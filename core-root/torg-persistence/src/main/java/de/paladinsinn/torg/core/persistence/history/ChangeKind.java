/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import org.hibernate.envers.RevisionType;

/** What a revision did with an object (ADR-066). */
public enum ChangeKind {
    /** The object was created, or the change log starts with it. */
    CREATED,
    /** The object was changed. A soft delete is a change as well: it sets the field {@code deleted}. */
    CHANGED,
    /** The object was removed from the database. */
    REMOVED;

    static ChangeKind of(final RevisionType type) {
        return switch (type) {
            case ADD -> CREATED;
            case MOD -> CHANGED;
            case DEL -> REMOVED;
        };
    }
}
