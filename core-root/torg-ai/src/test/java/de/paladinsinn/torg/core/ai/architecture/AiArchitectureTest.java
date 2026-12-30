/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The package rules of ADR-071 and the core module rules of ADR-033. */
class AiArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.ai";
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
    void theAdapterKnowsNoAutoConfiguration() {
        noClasses().that().resideInAPackage(ROOT + ".anthropic..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".autoconfigure..",
                        "org.springframework.boot..")
                .check(MODULE);
    }

    @Test
    void theModuleUsesNoApplicationModuleAndNoPersistenceOrWeb() {
        noClasses().that().resideInAPackage(ROOT + "..")
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex..",
                        "de.paladinsinn.torg.dcis..", "de.paladinsinn.torg.cen..", "jakarta.persistence..",
                        "org.springframework.web..", "org.springframework.ai.model.anthropic.autoconfigure..")
                .check(MODULE);
    }
}
