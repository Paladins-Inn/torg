/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** All catalog areas are sent again: the reference data first, then the cosms and factions, then the rest (ADR-003). */
class CatalogRepeatAllAreasTest {
    private static final UUID CALLER = new UUID(1, 1);

    @Test
    void everyAreaIsRepeatedInTheOrderThatTheReceiversNeed() {
        CatalogSnapshotQuery snapshots = mock(CatalogSnapshotQuery.class);
        when(snapshots.cosmIds()).thenReturn(List.of(new UUID(2, 1)));
        when(snapshots.factionIds()).thenReturn(List.of(new UUID(2, 2)));
        CatalogEntrySnapshotQuery entries = mock(CatalogEntrySnapshotQuery.class);
        when(entries.areas()).thenReturn(List.of(CatalogArea.PUBLICATION, CatalogArea.SPELL, CatalogArea.TAG));
        when(entries.ids(CatalogArea.PUBLICATION)).thenReturn(List.of(new UUID(3, 1)));
        when(entries.ids(CatalogArea.TAG)).thenReturn(List.of(new UUID(3, 2)));
        when(entries.ids(CatalogArea.SPELL)).thenReturn(List.of(new UUID(3, 3), new UUID(3, 4)));
        List<DomainEvent<?>> events = new ArrayList<>();

        int count = new CatalogRepeatService(snapshots, () -> Optional.of(CALLER), events::add, entries).repeatAll();

        assertThat(count).isEqualTo(6);
        assertThat(events).extracting(event -> (Object) event.payload()).containsExactly(
                new CatalogEntryRepeated("publications", new UUID(3, 1)), new CatalogEntryRepeated("tags", new UUID(3, 2)),
                new CatalogEntryRepeated("cosms", new UUID(2, 1)), new CatalogEntryRepeated("factions", new UUID(2, 2)),
                new CatalogEntryRepeated("spells", new UUID(3, 3)), new CatalogEntryRepeated("spells", new UUID(3, 4)),
                new CatalogRepeated(6, CALLER));
    }
}
