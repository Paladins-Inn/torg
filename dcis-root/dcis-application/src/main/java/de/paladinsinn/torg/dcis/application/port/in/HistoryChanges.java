/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the action of a history entry changed in the data object, as far as the reader may see it (ADR-053, ADR-066).
 *
 * @param entry         the id of the history entry.
 * @param created       whether the action created the data object, so there is no value before.
 * @param previousKnown whether the values before the change are known.
 * @param changes       the changed fields that the reader may see.
 * @param names         the names of the objects that the values refer to by their id, as far as the reader sees them.
 */
public record HistoryChanges(UUID entry, boolean created, boolean previousKnown, List<Change> changes,
                             Map<UUID, String> names) {
    /** Copies the collections. */
    public HistoryChanges {
        changes = List.copyOf(changes);
        names = Map.copyOf(names);
    }

    /**
     * The change of one field. The values are types of the JDK: a value of an enum is its name, an embedded value is a map
     * from its fields to their values, and a set is a list.
     *
     * @param field  the name of the field.
     * @param before the value before; {@code null} for an empty or an unknown value.
     * @param after  the value after; {@code null} for an empty value.
     * @param beforeHidden whether there may be a value before that the reader may not see; {@code before} is then {@code
     *               null}. It never tells whether there was one.
     */
    public record Change(String field, Object before, Object after, boolean beforeHidden) {
        /**
         * A change whose former value is not hidden.
         *
         * @param field  the name of the field.
         * @param before the value before; {@code null} for an empty or an unknown value.
         * @param after  the value after; {@code null} for an empty value.
         */
        public Change(final String field, final Object before, final Object after) {
            this(field, before, after, false);
        }
    }
}
