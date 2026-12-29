/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The history entries keep the revision of their action in the change log (ADR-053, ADR-066). */
class HistoryRevisionTest {
    private static final UUID MISSION = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T10:00:00Z"), ZoneOffset.UTC);

    private final HistoryPersistencePort persistence = mock(HistoryPersistencePort.class);
    private final HistoryRecorder recorder = new HistoryRecorder(persistence, entry -> entry, (key, arguments) -> key,
            CLOCK);

    @BeforeEach
    void storeEntries() {
        when(persistence.append(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static EventHistoryEntry entry() {
        return EventHistoryEntry.of(HistoryOwnerType.MISSION, MISSION, HistoryType.PUBLIC, "syn", false);
    }

    private static HistoryEvent event(final EventHistoryEntry entry) {
        return new MissionEvent(DcisChange.UPDATED, Mission.builder().id(MISSION).build(),
                EventHistory.of(null, null, entry));
    }

    @Test
    void anOrdinaryEntryGetsTheRevisionAfterTheCommit() {
        PendingHistory pending = recorder.record(event(entry()), () -> {
            throw new IllegalStateException("Only a legal entry asks for the revision.");
        });

        assertThat(pending.store(CLOCK.instant(), 7L)).extracting(HistoryEntry::getRevision).containsExactly(7L);
    }

    @Test
    void anEntryWithoutARevisionIsComplete() {
        assertThat(recorder.record(event(entry())).store(CLOCK.instant())).extracting(HistoryEntry::getRevision)
                .containsOnlyNulls();
    }

    @Test
    void aLegalEntryGetsTheRevisionOfItsTransaction() {
        recorder.record(event(entry().asLegal()), () -> 8L);

        verify(persistence).append(org.mockito.ArgumentMatchers.argThat(entry -> entry.isLegal()
                && Long.valueOf(8L).equals(entry.getRevision())));
    }

    @Test
    void aLegalEntryWhoseRevisionCannotBeStoredStopsTheAction() {
        assertThatThrownBy(() -> recorder.record(event(entry().asLegal()), () -> {
            throw new IllegalStateException("synthetic failure");
        })).isInstanceOf(LegalEntryNotWrittenException.class);
        verify(persistence, never()).append(any());
    }
}
