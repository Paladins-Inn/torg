/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * The Keycloak adapter of the shared security function is a driven adapter (ADR-005, ADR-064): it implements a port of
 * the application and depends on no other adapter, and no other adapter depends on it.
 */
class KeycloakAdapterArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.security";
    private static final String KEYCLOAK = ROOT + ".keycloak..";
    private static final JavaClasses MODULE = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void theKeycloakAdapterDependsOnTheApplicationAndTheDomainOnly() {
        noClasses().that().resideInAPackage(KEYCLOAK)
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".persistence..", ROOT + ".web..",
                        ROOT + ".api..", ROOT + ".security..", ROOT + ".autoconfigure..")
                .check(MODULE);
    }

    @Test
    void noOtherAdapterDependsOnTheKeycloakAdapter() {
        noClasses().that().resideInAnyPackage(ROOT + ".domain..", ROOT + ".application..", ROOT + ".persistence..",
                        ROOT + ".web..", ROOT + ".api..", ROOT + ".security..")
                .should().dependOnClassesThat().resideInAPackage(KEYCLOAK)
                .check(MODULE);
    }
}
