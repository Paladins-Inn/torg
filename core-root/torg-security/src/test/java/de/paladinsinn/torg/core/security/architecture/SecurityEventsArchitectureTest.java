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

/**
 * The domain events of the user profiles (ADR-005, ADR-064): they are framework-free records in
 * {@code domain.event}, and only the auto-configuration turns them into Spring application events; the use cases
 * publish them through the driven port {@code UserProfileEventPublisher}.
 */
class SecurityEventsArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.security";
    private static final JavaClasses MODULE = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void theEventsAreRecordsOfTheDomain() {
        classes().that().resideInAPackage(ROOT + ".domain.event..").and().areNotInterfaces().and().areNotEnums()
                .and().doNotHaveSimpleName("package-info")
                .should().beRecords()
                .check(MODULE);
    }

    @Test
    void onlyTheAutoConfigurationPublishesSpringEvents() {
        noClasses().that().resideOutsideOfPackage(ROOT + ".autoconfigure..")
                .should().dependOnClassesThat().haveFullyQualifiedName(
                        "org.springframework.context.ApplicationEventPublisher")
                .check(MODULE);
    }
}
