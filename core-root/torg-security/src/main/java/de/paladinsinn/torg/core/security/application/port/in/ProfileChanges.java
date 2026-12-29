/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * What the action of a history entry changed in a user profile, as far as the reader may see it (ADR-053, ADR-066).
 *
 * @param entry         the id of the history entry.
 * @param created       whether the action created the profile, so there is no value before.
 * @param previousKnown whether the values before the change are known.
 * @param changes       the changed fields that the reader may see.
 */
public record ProfileChanges(UUID entry, boolean created, boolean previousKnown, List<Change> changes) {
    /** Copies the changes. */
    public ProfileChanges {
        changes = List.copyOf(changes);
    }

    /**
     * The change of one field. The values are types of the JDK: a value of an enum is its name, and a set is a list.
     *
     * @param field  the name of the field.
     * @param before the value before; {@code null} for an empty or an unknown value.
     * @param after  the value after; {@code null} for an empty value.
     * @param beforeHidden whether there may be a value before that the reader may not see.
     */
    public record Change(String field, Object before, Object after, boolean beforeHidden) {
        /**
         * A change that hides nothing.
         *
         * @param field  the name of the field.
         * @param before the value before.
         * @param after  the value after.
         */
        public Change(final String field, final Object before, final Object after) {
            this(field, before, after, false);
        }
    }
}
