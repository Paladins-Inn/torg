/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.out.CatalogRepeatPermissionPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.event.DomainEventPublisher;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.UUID;

/**
 * Sends the present state of all catalog entries again (ADR-003, ADR-025): the publications and the tags first, then the
 * cosms and the factions, then the entries of the other areas, because a receiver may need what an entry names.
 */
@Slf4j
@RequiredArgsConstructor
public class CatalogRepeatService implements CatalogRepeatCommand {
    @NonNull
    private final CatalogSnapshotQuery snapshots;
    @NonNull
    private final CatalogRepeatPermissionPort permission;
    @NonNull
    private final DomainEventPublisher events;
    /** The entries of the other areas, or {@code null} for the factions and the cosms only. */
    private final CatalogEntrySnapshotQuery entries;

    /**
     * Sends the factions and the cosms only.
     *
     * <p>Explicit constructor: it supplies no query of the other areas, which Lombok cannot express.
     *
     * @param snapshots  the factions and the cosms
     * @param permission the permission of the caller
     * @param events     the publisher of the domain events
     */
    public CatalogRepeatService(final CatalogSnapshotQuery snapshots, final CatalogRepeatPermissionPort permission,
                                final DomainEventPublisher events) {
        this(snapshots, permission, events, null);
    }

    @Override
    public int repeatAll() {
        UUID caller = permission.permittedCaller().orElseThrow(() -> EditorialCatalogException.denied(
                "Only editors-in-chief and administrators can send the catalog entries again."));
        List<CatalogArea> others = entries == null ? List.of() : entries.areas();
        int count = 0;
        for (CatalogArea area : others) {
            if (!area.isProductBound()) {
                count += repeat(area, entries.ids(area));
            }
        }
        // The cosms before the factions: a receiver may need the cosm of a faction.
        count += repeat(CatalogArea.COSM, snapshots.cosmIds()) + repeat(CatalogArea.FACTION, snapshots.factionIds());
        for (CatalogArea area : others) {
            if (area.isProductBound()) {
                count += repeat(area, entries.ids(area));
            }
        }
        events.publish(new DomainEvent<>(CatalogRepeated.TYPE, new CatalogRepeated(count, caller)));
        log.info("Events of all catalog entries are sent again. entries={}, caller={}", count, caller);
        return count;
    }

    private int repeat(final CatalogArea area, final List<UUID> ids) {
        ids.forEach(entry -> events.publish(new DomainEvent<>(CatalogEntryRepeated.TYPE,
                new CatalogEntryRepeated(area.slug(), entry))));
        return ids.size();
    }
}
