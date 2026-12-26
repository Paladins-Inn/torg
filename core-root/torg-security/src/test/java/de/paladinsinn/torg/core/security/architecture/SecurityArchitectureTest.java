/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The hexagonal package rules of the shared security function (ADR-005, ADR-064) and the core module rules (ADR-033). */
class SecurityArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.security";
    private static final String DOMAIN = ROOT + ".domain..";
    private static final String APPLICATION = ROOT + ".application..";
    private static final String PERSISTENCE = ROOT + ".persistence..";
    private static final String WEB = ROOT + ".web..";
    private static final String API = ROOT + ".api..";
    private static final String SECURITY = ROOT + ".security..";
    private static final String AUTOCONFIGURE = ROOT + ".autoconfigure..";
    private static final JavaClasses MODULE = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void theDomainIsFrameworkFree() {
        classes().that().resideInAPackage(DOMAIN)
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "javax.crypto..", DOMAIN,
                        "lombok..", "org.slf4j..")
                .allowEmptyShould(true)
                .check(MODULE);
    }

    @Test
    void theApplicationUsesNeitherPersistenceNorWebNorSpring() {
        classes().that().resideInAPackage(APPLICATION)
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "javax.crypto..", DOMAIN,
                        APPLICATION, "lombok..", "org.slf4j..")
                .allowEmptyShould(true)
                .check(MODULE);
    }

    @Test
    void theAdaptersDependInwardOnly() {
        noClasses().that().resideInAPackage(PERSISTENCE)
                .should().dependOnClassesThat().resideInAnyPackage(WEB, API, SECURITY, AUTOCONFIGURE)
                .allowEmptyShould(true)
                .check(MODULE);
        noClasses().that().resideInAPackage(WEB)
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, API, AUTOCONFIGURE)
                .allowEmptyShould(true)
                .check(MODULE);
        noClasses().that().resideInAPackage(API)
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, WEB, AUTOCONFIGURE)
                .allowEmptyShould(true)
                .check(MODULE);
        noClasses().that().resideInAPackage(SECURITY)
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, WEB, API, AUTOCONFIGURE)
                .allowEmptyShould(true)
                .check(MODULE);
    }

    @Test
    void onlyTheAutoConfigurationWiresThePackages() {
        noClasses().that().resideOutsideOfPackage(AUTOCONFIGURE)
                .should().dependOnClassesThat().resideInAPackage(AUTOCONFIGURE)
                .check(MODULE);
    }

    @Test
    void theModuleKnowsNoSystem() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex..", "de.paladinsinn.torg.dcis..", "de.paladinsinn.torg.torgen..",
                        "de.paladinsinn.security..")
                .check(MODULE);
    }
}
