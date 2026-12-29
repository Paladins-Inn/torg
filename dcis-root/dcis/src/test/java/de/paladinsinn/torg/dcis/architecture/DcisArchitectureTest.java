/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.architecture;

import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.properties.HasName;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.dcis.api.configuration.DomainEventConfiguration;
import de.paladinsinn.torg.dcis.api.events.HistoryEventListener;
import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import de.paladinsinn.torg.dcis.application.service.PendingHistory;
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
        // The shared image function owns the transactions of its own persistence adapter (ADR-042), and so does the
        // persistence of the shared user profiles of torg-security (ADR-064) and the change log of torg-persistence
        // (ADR-066).
        String[] persistence = {"de.paladinsinn.torg.dcis.data..", "de.paladinsinn.torg.core.content.image..",
            "de.paladinsinn.torg.core.security.persistence..", "de.paladinsinn.torg.core.persistence.history.."};
        noMethods().that().areDeclaredInClassesThat().resideOutsideOfPackages(persistence)
                .should().beAnnotatedWith(Transactional.class)
                .check(CLASSES);
        noClasses().that().resideOutsideOfPackages(persistence)
                .should().beAnnotatedWith(Transactional.class)
                .check(CLASSES);
    }

    @Test
    void dcisUsesNoModuleOfTheTorgCodex() {
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex..",
                        "de.paladinsinn.drivethru..",
                        "de.paladinsinn.security..")
                .check(CLASSES);
    }

    @Test
    void theInnerModulesUseOnlyTheFrameworkFreePackagesOfTorgSecurity() {
        // Constitution, section 1: dcis-application may use the packages domain and application.port of torg-security;
        // the domain and the persistence of the DCIS use none of it (ADR-064).
        noClasses().that().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.application..",
                        "de.paladinsinn.torg.dcis.security..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.core.security.application.service..",
                        "de.paladinsinn.torg.core.security.persistence..",
                        "de.paladinsinn.torg.core.security.security..",
                        "de.paladinsinn.torg.core.security.web..",
                        "de.paladinsinn.torg.core.security.api..",
                        "de.paladinsinn.torg.core.security.keycloak..",
                        "de.paladinsinn.torg.core.security.autoconfigure..")
                .check(CLASSES);
        noClasses().that().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.domain..",
                        "de.paladinsinn.torg.dcis.data..")
                .should().dependOnClassesThat().resideInAPackage("de.paladinsinn.torg.core.security..")
                .check(CLASSES);
    }

    /** ADR-053: the history comes from the events, also outside the use cases. */
    @Test
    void onlyTheWiringAndTheAdaptersKnowThePortsOfTheHistory() {
        noClasses().that().resideInAnyPackage("de.paladinsinn.torg.dcis.api..", "de.paladinsinn.torg.dcis.web..",
                        "de.paladinsinn.torg.dcis.security..", "de.paladinsinn.torg.dcis.notifications..",
                        "de.paladinsinn.torg.dcis.discord..")
                .and().doNotHaveSimpleName("DomainEventConfiguration").and().doNotHaveSimpleName("OperativeConfiguration")
                .and().doNotHaveSimpleName("SharedProfileHistoryAdapter")
                .should().dependOnClassesThat().haveSimpleName("HistoryPersistencePort")
                .orShould().dependOnClassesThat().haveSimpleName("ProfileHistoryPort")
                .orShould().dependOnClassesThat().haveSimpleName("ProfileHistoryPersistencePort")
                .check(CLASSES);
        noClasses().that().doNotBelongToAnyOf(HistoryEventListener.class, DomainEventConfiguration.class,
                        HistoryRecorder.class, PendingHistory.class)
                .should().dependOnClassesThat().belongToAnyOf(HistoryRecorder.class, PendingHistory.class)
                .check(CLASSES);
        // The erasures are the two exceptions: they join the transaction of the deletion and of the purge.
        noClasses().that().doNotHaveSimpleName("HistoryService").and().doNotHaveSimpleName("JpaHistoryPersistenceAdapter")
                .should().callMethodWhere(JavaCall.Predicates.target(HasName.Predicates.name("replaceTexts")))
                .check(CLASSES);
    }

    @Test
    void onlyTheHistoryRecorderAndTheManualEntriesWriteTheHistory() {
        // The use cases publish domain events; HistoryService reads the history and stores the manual entries (ADR-053).
        noClasses().that().resideInAPackage("de.paladinsinn.torg.dcis.application.service..")
                .and().doNotHaveSimpleName("HistoryRecorder").and().doNotHaveSimpleName("HistoryService")
                .and().doNotHaveSimpleName("PendingHistory")
                // It only reads the entry whose changes it compares (ADR-066).
                .and().doNotHaveSimpleName("HistoryChangeService")
                .should().dependOnClassesThat().haveSimpleName("HistoryPersistencePort")
                .orShould().dependOnClassesThat().haveSimpleName("ProfileHistoryPort")
                .orShould().dependOnClassesThat().haveSimpleName("HistoryRecorder")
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
}
