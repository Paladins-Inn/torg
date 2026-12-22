/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The package rules of ADR-055 (section Module and Ports) and the core module rules of ADR-033. */
class NotificationsArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.notifications";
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
    void theServiceUsesOnlyTheApiAndSpringCoreAndContext() {
        classes().that().resideInAPackage(ROOT + ".service..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", ROOT + ".api..",
                        ROOT + ".service..", "org.springframework.core..", "org.springframework.context..",
                        "org.springframework.scheduling..", "org.springframework.transaction.support..",
                        "org.springframework.util..", "io.micrometer.context..", "org.slf4j..", "lombok..")
                .check(MODULE);
    }

    @Test
    void theDeliveryChannelsUseNeitherEachOtherNorTheTemplating() {
        noClasses().that().resideInAPackage(ROOT + ".mail..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".discord..", ROOT + ".templates..",
                        ROOT + ".service..", "gg.jte..", "com.vladsch.flexmark..", "org.owasp..")
                .check(MODULE);
        noClasses().that().resideInAPackage(ROOT + ".discord..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".mail..", ROOT + ".templates..",
                        ROOT + ".service..", "gg.jte..", "com.vladsch.flexmark..", "org.owasp..",
                        "jakarta.mail..")
                .check(MODULE);
    }

    @Test
    void theTemplatingKnowsNoDeliveryChannel() {
        noClasses().that().resideInAPackage(ROOT + ".templates..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".mail..", ROOT + ".discord..",
                        ROOT + ".service..", "jakarta.mail..", "org.springframework.web..")
                .check(MODULE);
    }

    @Test
    void onlyTheAutoConfigurationWiresThePackages() {
        noClasses().that().resideOutsideOfPackage(ROOT + ".autoconfigure..")
                .should().dependOnClassesThat().resideInAPackage(ROOT + ".autoconfigure..")
                .check(MODULE);
    }

    @Test
    void theModuleHasNoPersistenceNoDiscordLibraryAndNoSystemDependency() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex..", "de.paladinsinn.torg.dcis..", "de.paladinsinn.torg.torgen..",
                        "jakarta.persistence..", "org.hibernate..", "org.springframework.data..", "liquibase..",
                        "net.dv8tion..", "discord4j..", "org.javacord..")
                .check(MODULE);
    }
}
