/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The toast about the result of an action comes from the listener of its event, never from the action (ADR-024). */
class ToastArchitectureTest {
    @Test
    void onlyTheListenersOfTheEventsAskForTheToastOfAResult() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(noClasses()
                .that().haveSimpleNameNotEndingWith("ToastListener")
                .should().dependOnClassesThat().belongToAnyOf(ActionToasts.class)
                .orShould().accessField(UserToastRequested.Severity.class, "SUCCESS")
                .as("A result follows the commit of the action (ADR-024)"));
    }
}
