/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * dcis-domain stays framework-free and uses the Torg rules kernel of torg-domain, but no module of the Torg Codex
 * (constitution §1, ADR-033).
 */
class DcisDomainPurityArchitectureTest {
    private static final JavaClasses DOMAIN = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.dcis.domain");

    @Test
    void domainDoesNotDependOnFrameworks() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..",
                        "jakarta.persistence..",
                        "jakarta.validation..",
                        "org.hibernate..",
                        "org.mapstruct..",
                        "com.fasterxml.jackson..")
                .check(DOMAIN);
    }

    @Test
    void domainUsesNoModuleOfTheTorgCodex() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex..",
                        "de.paladinsinn.torg.dcis.application..",
                        "de.paladinsinn.torg.dcis.data..")
                .check(DOMAIN);
    }
}
