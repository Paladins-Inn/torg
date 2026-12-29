/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: the values before and after the action of a history entry (ADR-053, ADR-066).
 */
@FunctionalInterface
public interface HistoryChangeQuery {
    /**
     * Compares the data object before and after the action of an entry. The reader gets at most what the reader may see on the
     * entry and on the data object; a field that the rules do not name is left out.
     *
     * @param owner  the data object; the caller must be allowed to see it.
     * @param entry  the id of an entry of the data object.
     * @param caller the reader.
     * @return the changes, which may have no field; empty if the entry does not exist, the caller may not read it, or it has
     *         no revision.
     */
    Optional<HistoryChanges> changes(HistoryOwner owner, UUID entry, OperativeCaller caller);
}
