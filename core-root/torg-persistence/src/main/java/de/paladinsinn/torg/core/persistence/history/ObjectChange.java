/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import java.util.List;

/**
 * What one revision changed in one object (ADR-066). It names every audited field that the revision changed, internal ones
 * included: the caller MUST remove the fields that the reader may not see on the object.
 *
 * @param revision      the revision with its time and its actor.
 * @param previousKnown whether the change log knows the state before the change. It does not know it if the object is older
 *                      than its first revision, for example after a data load.
 * @param fields        the changed fields in the order of the entity.
 */
public record ObjectChange(ObjectRevision revision, boolean previousKnown, List<FieldChange> fields) {
    /** Copies the list. */
    public ObjectChange {
        fields = List.copyOf(fields);
    }
}
