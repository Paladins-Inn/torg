/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * torg-domain stays framework-free (constitution §1, ADR-005, ADR-033).
 */
class TorgDomainPurityArchitectureTest {
    private static final JavaClasses DOMAIN = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.core.domain");

    @Test
    void domainDoesNotDependOnFrameworks() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..",
                        "jakarta.persistence..",
                        "org.hibernate..",
                        "com.fasterxml.jackson..",
                        "jakarta.enterprise..",
                        "org.eclipse.microprofile..")
                .check(DOMAIN);
    }

    @Test
    void domainDoesNotDependOnSelfContainedSystems() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex..",
                        "de.paladinsinn.torg.dcis..")
                .check(DOMAIN);
    }
}
