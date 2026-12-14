/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

/**
 * Hexagonal module boundaries of the DCIS and the shared Torg core modules (constitution §1/§2, ADR-005,
 * ADR-033).
 */
class DcisArchitectureTest {
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.dcis", "de.paladinsinn.torg.core");

    private static final String[] FRAMEWORKS = {
        "org.springframework..", "jakarta.persistence..", "org.hibernate..", "org.mapstruct.."
    };

    @Test
    void domainIsFrameworkFreeAndDependsOnNothingOutward() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                .orShould().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.application..",
                        "de.paladinsinn.torg.dcis.security..",
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.api..")
                .check(CLASSES);
    }

    @Test
    void useCasesAndPortsAreFrameworkFree() {
        noClasses().that().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.application.port..",
                        "de.paladinsinn.torg.dcis.application.service..")
                .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                .orShould().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.api..")
                .check(CLASSES);
    }

    @Test
    void securityIntegrationDoesNotReachIntoPersistenceOrWeb() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.security..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.api..",
                        "jakarta.persistence..")
                .check(CLASSES);
    }

    @Test
    void persistenceDoesNotDependOnSecurityOrWeb() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.data..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.api..",
                        "de.paladinsinn.torg.dcis.security..",
                        "org.springframework.security..")
                .check(CLASSES);
    }

    @Test
    void persistenceAdaptersLiveInTheOutboundAdapterPackage() {
        classes().that().resideInAPackage("de.paladinsinn.torg.dcis.data..")
                .and().haveSimpleNameEndingWith("Adapter")
                .should().resideInAPackage("de.paladinsinn.torg.dcis.data.adapter.out..")
                .check(CLASSES);
    }

    @Test
    void transactionsAreOnlyDemarcatedInPersistence() {
        // The shared image function owns the transactions of its own persistence adapter (ADR-042).
        noMethods().that().areDeclaredInClassesThat()
                .resideOutsideOfPackages("de.paladinsinn.torg.dcis.data..", "de.paladinsinn.torg.core.images..")
                .should().beAnnotatedWith(Transactional.class)
                .check(CLASSES);
        noClasses().that().resideOutsideOfPackages("de.paladinsinn.torg.dcis.data..", "de.paladinsinn.torg.core.images..")
                .should().beAnnotatedWith(Transactional.class)
                .check(CLASSES);
    }

    @Test
    void dcisOnlyUsesTheCodexDomainModel() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex.application..",
                        "de.paladinsinn.torg.codex.data..",
                        "de.paladinsinn.torg.codex.api..",
                        "de.paladinsinn.torg.codex.web..",
                        "de.paladinsinn.torg.codex.security..",
                        "de.paladinsinn.drivethru..",
                        "de.paladinsinn.security..")
                .check(CLASSES);
    }

    @Test
    void torgCoreDoesNotDependOnTheSelfContainedSystems() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.core..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis..",
                        "de.paladinsinn.torg.codex..")
                .check(CLASSES);
    }

    @Test
    void webAndApiAreOutermostLayers() {
        noClasses().that().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.domain..",
                        "de.paladinsinn.torg.dcis.application..",
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.security..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.web..",
                        "de.paladinsinn.torg.dcis.api..")
                .check(CLASSES);
    }

    @Test
    void webDoesNotUsePersistenceNorTheApiAdapters() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.web..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.api..",
                        "jakarta.persistence..")
                .check(CLASSES);
    }

    @Test
    void apiDoesNotUsePersistenceNorTheWebAdapters() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.api.controller..")
                .or().resideInAPackage("de.paladinsinn.torg.dcis.api.mapper..")
                .or().resideInAPackage("de.paladinsinn.torg.dcis.api.dto..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.web..",
                        "jakarta.persistence..")
                .check(CLASSES);
    }

    @Test
    void controllersAreNotCalledByOtherControllers() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.web..")
                .should().dependOnClassesThat().resideInAPackage("de.paladinsinn.torg.dcis.api..")
                .check(CLASSES);
    }
}
