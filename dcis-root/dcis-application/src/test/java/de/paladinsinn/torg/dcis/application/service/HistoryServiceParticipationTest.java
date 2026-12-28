/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

/**
 * The default texts of the changes of registrations, which name the operative by its id (ADR-053, ADR-041).
 */
@ExtendWith(MockitoExtension.class)
class HistoryServiceParticipationTest {
    @Mock
    private HistoryPersistencePort persistence;

    @Test
    void theEntryOfARegistrationNamesTheOperativeById() {
        UUID briefing = UUID.randomUUID();
        UUID operative = UUID.randomUUID();
        HistoryOwner owner = new HistoryOwner(HistoryOwnerType.BRIEFING, briefing, ServiceFixtures.COMMANDER_ID);

        HistoryEntry registered = recorded(owner, HistoryEntries.participation(owner, HistoryAction.REGISTERED,
                operative), ServiceFixtures.PLAYER_A_ID);
        HistoryEntry confirmed = recorded(owner, HistoryEntries.participation(owner, HistoryAction.CONFIRMED,
                operative), ServiceFixtures.COMMANDER_ID);

        assertThat(registered.getOwnerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(registered.getOwnerId()).isEqualTo(briefing);
        assertThat(registered.getCreator()).isEqualTo(ServiceFixtures.PLAYER_A_ID);
        assertThat(registered.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(registered.getCreated()).isEqualTo(NOW);
        assertThat(registered.getData()).isEqualTo("Registered operative " + operative);
        assertThat(confirmed.getData()).isEqualTo("Confirmed operative " + operative);
        assertThat(confirmed.getCreator()).isEqualTo(ServiceFixtures.COMMANDER_ID);
    }

    @Test
    void theEntryOfADebriefOfAReportBelongsToTheReport() {
        UUID report = UUID.randomUUID();
        UUID operative = UUID.randomUUID();
        HistoryOwner owner = new HistoryOwner(HistoryOwnerType.REPORT, report, null);

        HistoryEntry entry = recorded(owner, HistoryEntries.participation(owner, HistoryAction.DEBRIEFED, operative),
                ServiceFixtures.COMMANDER_ID);

        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.REPORT);
        assertThat(entry.getOwnerId()).isEqualTo(report);
        assertThat(entry.getData()).isEqualTo("Debriefed operative " + operative);
    }

    /** Writes the requested entry through a real recorder and returns what the persistence port received. */
    private HistoryEntry recorded(final HistoryOwner owner, final EventHistoryEntry requested, final UUID actor) {
        PendingHistory pending = new HistoryRecorder(persistence, persistence::append, ServiceFixtures.TEXTS,
                ServiceFixtures.CLOCK)
                .record(new MissionEvent(DcisChange.UPDATED, Mission.builder().id(owner.id()).build(),
                        EventHistory.of(actor, null, requested)));
        pending.store(pending.occurredAt());
        ArgumentCaptor<HistoryEntry> appended = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).append(appended.capture());
        clearInvocations(persistence);
        return appended.getValue();
    }
}
