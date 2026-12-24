/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import org.junit.jupiter.api.Test;

import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * A blank history entry of a balance change is the same as none: the service writes the default text (ADR-062).
 */
class FactionXpServiceBlankEntryTest {
    @Test
    void aBlankHistoryEntryGetsTheDefaultText() {
        DecisionPointFixtures.Accounts accounts = new DecisionPointFixtures.Accounts();
        FactionXpService service = new FactionXpService(DecisionPointFixtures.factions(), accounts,
                new HistoryService(mock(HistoryPersistencePort.class), TEXTS, CLOCK), TEXTS, CLOCK);

        service.change(ALPHA, 10, null, "  ", JUDGE);

        assertThat(accounts.entries).extracting(HistoryEntry::getData).containsExactly("Changed XP from 0 to 10");
    }
}
