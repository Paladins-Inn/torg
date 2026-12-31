/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.access.PublicEntry;
import de.paladinsinn.torg.codex.domain.access.PublicTeaser;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: the public state of the catalog entries of every area except the factions and the cosms for other
 * systems (ADR-003, ADR-019); {@link CatalogSnapshotQuery} answers for those two. It answers without regard to the
 * caller: it reads as an anonymous reader ({@code OwnedProducts.anonymous()}), never with the products of the current
 * caller, so it returns only what an anonymous reader sees.
 */
public interface CatalogEntrySnapshotQuery {
    /**
     * The public state of an entry with its revision.
     *
     * @param state    the public state, an allow-list record of the area
     * @param revision the editorial revision, which grows with every change
     */
    record Snapshot(PublicEntry state, long revision) {
    }

    /**
     * Lists the areas of this query in the order in which other systems should receive them: the publications and the
     * tags first, because the other entries name them.
     *
     * @return the areas
     */
    List<CatalogArea> areas();

    /**
     * Reads an entry.
     *
     * @param area the area of the entry
     * @param id   the id of the entry
     * @return its public state; empty for an unknown or unassigned entry and for an area of another query
     */
    Optional<Snapshot> find(CatalogArea area, UUID id);

    /**
     * Reduces the last state of an entry that no query finds any more.
     *
     * @param entry the last state
     * @return its public state; empty for an unassigned entry and for an area of another query
     */
    Optional<PublicEntry> lastStateOf(CatalogEntry entry);

    /**
     * Reads the purchase teaser of a product-bound entry that an anonymous reader cannot read at all.
     *
     * @param area the area of the entry
     * @param id   the id of the entry
     * @return the teaser; empty if an anonymous reader may read the entry, for an unknown or unassigned entry, and for the
     *         publications and the tags
     */
    Optional<PublicTeaser> teaserOf(CatalogArea area, UUID id);

    /**
     * Lists the ids of all entries of an area, also of those that a reader sees only as a teaser.
     *
     * @param area the area
     * @return the ids, sorted by the name of the entry; empty for an area of another query
     */
    List<UUID> ids(CatalogArea area);
}
