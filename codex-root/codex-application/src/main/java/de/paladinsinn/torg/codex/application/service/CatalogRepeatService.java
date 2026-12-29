/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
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

/** Sends the present state of all factions and cosms again (ADR-003, ADR-025). */
@Slf4j
@RequiredArgsConstructor
public class CatalogRepeatService implements CatalogRepeatCommand {
    @NonNull
    private final CatalogSnapshotQuery snapshots;
    @NonNull
    private final CatalogRepeatPermissionPort permission;
    @NonNull
    private final DomainEventPublisher events;

    @Override
    public int repeatAll() {
        UUID caller = permission.permittedCaller().orElseThrow(() -> EditorialCatalogException.denied(
                "Only editors-in-chief and administrators can send the factions and cosms again."));
        // The cosms first: a receiver may need the cosm of a faction.
        int count = repeat(CatalogArea.COSM, snapshots.cosmIds()) + repeat(CatalogArea.FACTION, snapshots.factionIds());
        events.publish(new DomainEvent<>(CatalogRepeated.TYPE, new CatalogRepeated(count, caller)));
        log.info("Events of all factions and cosms are sent again. entries={}, caller={}", count, caller);
        return count;
    }

    private int repeat(final CatalogArea area, final List<UUID> entries) {
        entries.forEach(entry -> events.publish(new DomainEvent<>(CatalogEntryRepeated.TYPE,
                new CatalogEntryRepeated(area.slug(), entry))));
        return entries.size();
    }
}
