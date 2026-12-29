/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryChangeService;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryRecorder;
import de.paladinsinn.torg.core.security.application.service.UserProfileService;
import de.paladinsinn.torg.core.security.autoconfigure.TorgHistoryConfiguration;
import de.paladinsinn.torg.core.security.autoconfigure.TorgSecurityServiceConfiguration;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.persistence.JpaProfileHistoryPersistenceAdapter;
import de.paladinsinn.torg.core.security.persistence.TorgSecurityPersistenceConfiguration;
import de.paladinsinn.torg.core.security.persistence.TorgUserProfileHistoryRepository;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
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
    private static final String HISTORY = ROOT + ".history..";
    private static final String DISCORD = ROOT + ".discord..";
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
    void theHistoryWriterKnowsNoOtherAdapter() {
        noClasses().that().resideInAPackage(HISTORY)
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, WEB, API, SECURITY, AUTOCONFIGURE)
                .check(MODULE);
    }

    /** ADR-053: the history comes from the events; only the recorder and the use case of the manual entries store it. */
    @Test
    void onlyTheRecorderAndTheManualEntriesWriteTheHistory() {
        noClasses().that().doNotBelongToAnyOf(ProfileHistoryRecorder.class, UserProfileService.class)
                .should().callMethod(ProfileHistoryPersistencePort.class, "append", ProfileHistoryEvent.class)
                .check(MODULE);
        noClasses().that().resideOutsideOfPackage(PERSISTENCE)
                .and().doNotBelongToAnyOf(ProfileHistoryRecorder.class, UserProfileService.class,
                        ProfileHistoryChangeService.class,
                        TorgHistoryConfiguration.class, TorgSecurityServiceConfiguration.class,
                        ProfileHistoryPersistencePort.class)
                .should().dependOnClassesThat().belongToAnyOf(ProfileHistoryPersistencePort.class)
                .check(MODULE);
        noClasses().that().belongToAnyOf(UserProfileService.class)
                .should().dependOnClassesThat().belongToAnyOf(ProfileHistoryRecorder.class)
                .check(MODULE);
        noClasses().that().doNotBelongToAnyOf(JpaProfileHistoryPersistenceAdapter.class,
                        TorgUserProfileHistoryRepository.class, TorgSecurityPersistenceConfiguration.class)
                .should().dependOnClassesThat().haveSimpleName("TorgUserProfileHistoryRepository")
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
                        "de.paladinsinn.torg.cen..", "de.paladinsinn.security..")
                .check(MODULE);
    }

    /** ADR-038: the sibling core modules stay out, and the bot needs no Discord library. */
    @Test
    void theModuleKnowsNeitherTheNotificationsNorTheContentNorADiscordLibrary() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.core.notifications..",
                        "de.paladinsinn.torg.core.content..", "net.dv8tion..", "discord4j..")
                .check(MODULE);
    }

    /** ADR-038: the shared Discord adapter stands on its own; only the auto-configuration knows it. */
    @Test
    void theDiscordAdapterAndTheOtherPackagesDoNotKnowEachOther() {
        noClasses().that().resideInAPackage(DISCORD)
                .should().dependOnClassesThat(resideInAPackage(ROOT + "..").and(not(resideInAPackage(DISCORD))))
                .check(MODULE);
        noClasses().that().resideOutsideOfPackages(DISCORD, AUTOCONFIGURE)
                .should().dependOnClassesThat().resideInAPackage(DISCORD)
                .check(MODULE);
    }
}
