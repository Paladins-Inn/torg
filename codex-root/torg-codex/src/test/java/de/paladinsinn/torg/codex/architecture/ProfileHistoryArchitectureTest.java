/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryRecorder;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The history of the user profiles comes from their events; torg-security alone writes it (ADR-053, ADR-064). */
class ProfileHistoryArchitectureTest {
    @Test
    void theApplicationWritesNoHistoryOfTheUserProfiles() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(noClasses()
                .should().dependOnClassesThat().belongToAnyOf(ProfileHistoryPersistencePort.class,
                        ProfileHistoryRecorder.class, HistoryWriter.class)
                .as("The history of the profiles comes from their events (ADR-053)"));
    }
}
