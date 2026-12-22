/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * The default texts of the changes of registrations, which name the operative by its id (ADR-053, ADR-041).
 */
@ExtendWith(MockitoExtension.class)
class HistoryServiceParticipationTest {
    @Mock
    private HistoryPersistencePort persistence;

    @Test
    void theEntryOfARegistrationNamesTheOperativeById() {
        HistoryService service = ServiceFixtures.history(persistence);
        UUID briefing = UUID.randomUUID();
        UUID operative = UUID.randomUUID();
        HistoryOwner owner = new HistoryOwner(HistoryOwnerType.BRIEFING, briefing, ServiceFixtures.COMMANDER_ID);

        HistoryEntry registered = service.participationEntryFor(owner, HistoryAction.REGISTERED, operative, PLAYER_A);
        HistoryEntry confirmed = service.participationEntryFor(owner, HistoryAction.CONFIRMED, operative, COMMANDER);

        assertThat(registered.getOwnerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(registered.getOwnerId()).isEqualTo(briefing);
        assertThat(registered.getCreator()).isEqualTo(ServiceFixtures.PLAYER_A_ID);
        assertThat(registered.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(registered.getCreated()).isEqualTo(NOW);
        assertThat(registered.getData()).isEqualTo("Registered operative " + operative);
        assertThat(confirmed.getData()).isEqualTo("Confirmed operative " + operative);
        assertThat(confirmed.getCreator()).isEqualTo(ServiceFixtures.COMMANDER_ID);
        verifyNoInteractions(persistence);
    }

    @Test
    void theEntryOfADebriefOfAReportBelongsToTheReport() {
        HistoryService service = ServiceFixtures.history(persistence);
        UUID report = UUID.randomUUID();
        UUID operative = UUID.randomUUID();

        HistoryEntry entry = service.participationEntryFor(new HistoryOwner(HistoryOwnerType.REPORT, report, null),
                HistoryAction.DEBRIEFED, operative, COMMANDER);

        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.REPORT);
        assertThat(entry.getOwnerId()).isEqualTo(report);
        assertThat(entry.getData()).isEqualTo("Debriefed operative " + operative);
    }
}
