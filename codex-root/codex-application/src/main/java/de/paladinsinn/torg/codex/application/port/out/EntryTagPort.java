/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port reading the tag assignments of catalog entries (ADR-035). Assignments are written only through the
 * editorial save ({@link EditorialCatalogWritePort.Tagging}), in the transaction of the entry.
 */
public interface EntryTagPort {
    /** No assignments, for compositions without tagging. */
    EntryTagPort NONE = (area, entries) -> Map.of();

    /**
     * The tags assigned to entries of one area.
     *
     * @param area the entries' catalog area
     * @param entries entry UUIDs
     * @return tag UUIDs per entry; entries without tags are absent
     */
    Map<UUID, Set<UUID>> tagsOf(CatalogArea area, Collection<UUID> entries);
}
