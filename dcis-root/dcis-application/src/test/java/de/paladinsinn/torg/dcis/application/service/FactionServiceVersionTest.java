/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The version of a faction in its change (optimistic locking, to-do 37). All data is synthetic.
 */
@ExtendWith(MockitoExtension.class)
class FactionServiceVersionTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC);
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"),
            UUID.fromString("00000000-0000-4000-8000-0000000000e1"));
    private static final CatalogReferencePort CATALOG = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("syn-faction");
        }

        @Override
        public List<String> cosms() {
            return List.of(Faction.DEFAULT_COSM);
        }

        @Override
        public Map<String, UUID> cosmIds() {
            return Map.of(Faction.DEFAULT_COSM, Faction.DEFAULT_COSM_ID);
        }
    };

    @Mock
    private FactionPersistencePort persistence;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private FactionService service;
    private Faction stored;

    @BeforeEach
    void setUp() {
        HistoryRecorder recorder = new HistoryRecorder(historyPersistence, historyPersistence::append,
                (key, arguments) -> key + (arguments.length == 0 ? "" : " " + arguments[0]), CLOCK);
        service = new FactionService(persistence, new FactionNamingPolicy(), CATALOG,
                new ArbitrationFixtures.RecordingEvents(recorder), CLOCK);
        stored = Faction.newFor("syn-faction", "SYN Faction", null, Faction.DEFAULT_COSM, Faction.DEFAULT_COSM_ID,
                null, CLOCK).toBuilder().version(4).build();
    }

    @Test
    void aFormOfAnOlderVersionIsRefusedByIdAndBySlug() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.findBySlug(stored.getSlug())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.update(stored.getId(), 3, "SYN Renamed", null, null, null, ORGA))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, changed -> {
                    assertThat(changed.getType()).isEqualTo(HistoryOwnerType.FACTION);
                    assertThat(changed.getId()).isEqualTo(stored.getId());
                });
        assertThatThrownBy(() -> service.updateBySlug(stored.getSlug(), 5, "SYN Renamed", null, null, null, ORGA))
                .isInstanceOf(ConcurrentChangeException.class);
        verify(persistence, never()).save(any(Faction.class));
    }

    @Test
    void theCurrentVersionOrNoVersionSavesWithTheStoredVersion() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.findBySlug(stored.getSlug())).thenReturn(Optional.of(stored));
        when(persistence.save(any(Faction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.update(stored.getId(), 4, "SYN Renamed", null, null, null, ORGA).getVersion())
                .isEqualTo(4);
        assertThat(service.updateBySlug(stored.getSlug(), null, "SYN Again", null, null, null, ORGA).getVersion())
                .isEqualTo(4);
        assertThat(service.update(stored.getId(), "SYN Third", null, null, null, ORGA).getVersion()).isEqualTo(4);
        assertThat(service.updateBySlug(stored.getSlug(), "SYN Fourth", null, null, null, ORGA).getVersion())
                .isEqualTo(4);
    }
}
