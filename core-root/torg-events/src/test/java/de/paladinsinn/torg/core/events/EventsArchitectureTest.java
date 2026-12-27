/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The package rules of {@code torg-events} (ADR-003) and the core module rules of ADR-033. */
class EventsArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.events";
    private static final JavaClasses MODULE = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void theApiIsFrameworkFree() {
        classes().that().resideInAPackage(ROOT + ".api..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", ROOT + ".api..")
                .check(MODULE);
    }

    @Test
    void onlyTheAutoConfigurationKnowsSpringBootAndSpringSecurity() {
        noClasses().that().resideOutsideOfPackage(ROOT + ".autoconfigure..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework.boot..",
                        "org.springframework.security..")
                .check(MODULE);
    }

    @Test
    void theModuleUsesNoPersistenceAndNoSystem() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..",
                        "org.springframework.data..", "org.springframework.jdbc..", "de.paladinsinn.torg.codex..",
                        "de.paladinsinn.torg.dcis..", "de.paladinsinn.security..")
                .check(MODULE);
    }
}
