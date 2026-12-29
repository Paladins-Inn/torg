/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryRecorder;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Hexagonal module boundaries of Core Earth News (constitution §1/§2, ADR-005, ADR-065).
 */
class CenArchitectureTest {
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.cen");

    private static final String[] FRAMEWORKS = {
        "org.springframework..", "jakarta.persistence..", "org.hibernate..", "org.mapstruct..", "tools.jackson..",
        "com.fasterxml.."
    };

    @Test
    void theDomainIsFrameworkFreeAndDependsOnNothingOutward() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.cen.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                .orShould().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.cen.application..",
                        "de.paladinsinn.torg.cen.data..", "de.paladinsinn.torg.cen.web..",
                        "de.paladinsinn.torg.cen.events..", "de.paladinsinn.torg.cen.security..")
                .check(CLASSES);
    }

    @Test
    void theUseCasesAndPortsAreFrameworkFree() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.cen.application..")
                .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                .orShould().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.cen.data..",
                        "de.paladinsinn.torg.cen.web..", "de.paladinsinn.torg.cen.events..",
                        "de.paladinsinn.torg.cen.security..")
                .check(CLASSES);
    }

    @Test
    void thePersistenceKnowsNoWebSecurityOrEvents() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.cen.data..")
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.cen.web..",
                        "de.paladinsinn.torg.cen.security..", "de.paladinsinn.torg.cen.events..",
                        "org.springframework.security..", "de.paladinsinn.torg.core.events..")
                .check(CLASSES);
    }

    @Test
    void theAdaptersReachThePersistenceOnlyThroughThePorts() {
        noClasses().that().resideInAnyPackage("de.paladinsinn.torg.cen.web..", "de.paladinsinn.torg.cen.events..",
                        "de.paladinsinn.torg.cen.security..", "de.paladinsinn.torg.cen.jobs..")
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.cen.data..",
                        "jakarta.persistence..", "org.springframework.data..", "org.springframework.jdbc..")
                .check(CLASSES);
    }

    @Test
    void cenUsesNoModuleOfTheOtherSystems() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.dcis..",
                "de.paladinsinn.torg.codex..").check(CLASSES);
    }

    @Test
    void thePersistenceAdaptersLiveInTheAdapterPackage() {
        classes().that().resideInAPackage("de.paladinsinn.torg.cen.data..").and().haveSimpleNameEndingWith("Adapter")
                .should().resideInAPackage("de.paladinsinn.torg.cen.data.adapter..").check(CLASSES);
    }

    /** The toast about the result of an action comes from the listener of its domain event, never from the action. */
    @Test
    void onlyTheListenersOfTheEventsAskForTheToastOfAResult() {
        noClasses().that().haveSimpleNameNotEndingWith("ToastListener")
                .and().resideOutsideOfPackages(UserToastRequested.class.getPackageName(),
                        "de.paladinsinn.torg.core.content.message")
                .should().dependOnClassesThat().belongToAnyOf(ActionToasts.class)
                .orShould().accessField(UserToastRequested.Severity.class, "SUCCESS")
                .because("ADR-024: a result follows the commit of the action")
                .check(CLASSES);
    }

    /** The history of the user profiles comes from their events; torg-security alone writes it (ADR-053, ADR-064). */
    @Test
    void theApplicationWritesNoHistoryOfTheUserProfiles() {
        noClasses().should().dependOnClassesThat().belongToAnyOf(ProfileHistoryPersistencePort.class,
                        ProfileHistoryRecorder.class, HistoryWriter.class)
                .check(CLASSES);
    }
}
