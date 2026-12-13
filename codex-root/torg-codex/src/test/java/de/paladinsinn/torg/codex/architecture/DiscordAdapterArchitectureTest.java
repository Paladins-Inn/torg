/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import com.tngtech.archunit.core.domain.JavaModifier;
import org.junit.jupiter.api.Test;
import org.springframework.context.event.EventListener;

import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.metaAnnotatedWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Keeps the Discord interactions adapter (ADR-038, MT03) a separate inbound surface that reaches the catalog only
 * through the driving ports and the single censoring mechanism.
 */
class DiscordAdapterArchitectureTest {

    private static final String DISCORD = "de.paladinsinn.torg.codex.discord..";

    @Test
    void discordAdapterDoesNotUseTheWebUi() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(noClasses()
                .that().resideInAnyPackage(DISCORD)
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex.web..")
                .as("The Discord adapter must not depend on the web UI (ADR-038)"));
    }

    @Test
    void webUiAndRestApiDoNotUseTheDiscordAdapter() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(noClasses()
                .that().resideInAnyPackage("de.paladinsinn.torg.codex.web..", "de.paladinsinn.torg.codex.api..")
                .should().dependOnClassesThat().resideInAnyPackage(DISCORD)
                .as("Web UI and REST API must not depend on the Discord adapter (ADR-038)")
                .allowEmptyShould(true));
    }

    @Test
    void discordAdapterNeverTouchesPersistenceOrOwnershipResolution() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(noClasses()
                .that().resideInAnyPackage(DISCORD)
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex.data..",
                        "de.paladinsinn.torg.codex.application.port.out..")
                .orShould().dependOnClassesThat().haveSimpleName("ProductOwnershipResolver")
                .as("The Discord adapter reads the catalog only through driving ports and the censor factory "
                        + "(ADR-019, ADR-038)"));
    }

    @Test
    void eventListenersCanBeProxiedBySpringModulithObservability() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(classes()
                .that().resideInAnyPackage("de.paladinsinn..")
                .and().containAnyMethodsThat(metaAnnotatedWith(EventListener.class))
                .should().notHaveModifier(JavaModifier.FINAL)
                .as("Spring Modulith observability wraps event listeners in CGLIB proxies, so listener beans must "
                        + "not be final")
                .allowEmptyShould(true));
    }
}
