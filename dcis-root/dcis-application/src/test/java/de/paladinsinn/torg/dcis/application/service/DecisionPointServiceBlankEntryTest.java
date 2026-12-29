/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.stored;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * A blank history entry of a rating is the same as none: the service writes the default text (ADR-062).
 */
class DecisionPointServiceBlankEntryTest {
    @Test
    void aBlankHistoryEntryOfARatingGetsTheDefaultText() {
        DecisionPointFixtures.Points points = new DecisionPointFixtures.Points();
        DecisionPointFixtures.Accounts accounts = new DecisionPointFixtures.Accounts();
        DecisionPointService service = new DecisionPointService(points, DecisionPointFixtures.factions(),
                accounts, CATALOG, new DecisionPointPolicy(), DecisionPointFixtures.events(points, accounts), CLOCK, () -> Campaign.START);
        DecisionPoint due = points.put(stored(NOW));

        service.rate(due.getId(), Map.of(ALPHA, 1, BETA, 1), null, "Synthetic world history.", "   ", ORGA);

        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Rated world history");
    }
}
