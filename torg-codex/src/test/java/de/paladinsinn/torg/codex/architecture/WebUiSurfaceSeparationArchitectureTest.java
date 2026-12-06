/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import com.tngtech.archunit.library.GeneralCodingRules;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Enforces Web UI surface isolation (reader {@code web.codex} vs. reserved {@code web.admin}),
 * single-mechanism censoring in web adapters, and SLF4J-only logging (invariants W2–W4,
 * FR-018, FR-019, ADR-020, ADR-022).
 */
class WebUiSurfaceSeparationArchitectureTest {

    @Test
    void editorialValuesAndQueriesDoNotReachReaderRoutes() {
        noClasses().that().resideInAnyPackage("..web.codex..", "..api.controller..", "..api.dto..", "..api.mapper..")
                .should().dependOnClassesThat().haveSimpleNameStartingWith("Editorial")
                .orShould().dependOnClassesThat().resideInAnyPackage("..api.admin..", "..web.admin..")
                .orShould().callMethod(RestrictedCatalogQuery.class, "editorialDetail", java.util.UUID.class)
                .orShould().callMethod(RestrictedCatalogQuery.class, "editorialSearch", String.class, int.class, int.class)
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void neitherAdminAdapterReadsPersistence() {
        noClasses().that().resideInAnyPackage("..api.admin..", "..web.admin..")
                .should().dependOnClassesThat().resideInAnyPackage("..codex.data..",
                        "..application.port.out..", "jakarta.persistence..", "org.springframework.data..")
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void w2_readerSurfaceDoesNotDependOnAdminSurface() {
        noClasses()
                .that().resideInAnyPackage("de.paladinsinn.torg.codex.web.codex..")
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex.web.admin..")
                .as("W2: reader UI (web.codex) must not depend on the admin UI surface (web.admin)")
                .allowEmptyShould(true)
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void w2_adminSurfaceDoesNotDependOnReaderSurface() {
        noClasses()
                .that().resideInAnyPackage("de.paladinsinn.torg.codex.web.admin..")
                .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex.web.codex..")
                .as("W2: admin UI surface (web.admin) must not depend on the reader UI (web.codex)")
                .allowEmptyShould(true)
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void w3_webAdaptersDoNotTouchOwnershipResolverOrGrantedAuthorityDirectly() {
        noClasses()
                .that().resideInAnyPackage("de.paladinsinn.torg.codex.web..")
                .should().dependOnClassesThat().haveSimpleName("ProductOwnershipResolver")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.security.core.GrantedAuthority")
                .as("W3: web adapters must use CallerProductsPort / CurrentUserCensorFactory rather than "
                        + "ProductOwnershipResolver or GrantedAuthority directly")
                .allowEmptyShould(true)
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void w4_productionCodeUsesSlf4jOnlyWithoutStandardStreamsOrConcreteLogback() {
        noClasses()
                .that().resideInAnyPackage("de.paladinsinn..")
                .should().dependOnClassesThat().resideInAnyPackage("java.util.logging..", "ch.qos.logback..")
                .as("W4: production code must log exclusively via SLF4J (ADR-022)")
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);

        noClasses()
                .that().resideInAnyPackage("de.paladinsinn..")
                .should(GeneralCodingRules.ACCESS_STANDARD_STREAMS)
                .as("W4: production code must not write to System.out or System.err (ADR-022)")
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void w5_applicationKeyAccessorIsConfinedToDriveThruAndSecurityIntegrationPackages() {
        noClasses()
                .that().resideOutsideOfPackages(
                        "de.paladinsinn.drivethru..",
                        "de.paladinsinn.security..")
                .should().callMethod(DrivethruToken.class, "getApplicationKey")
                .as("W5: DrivethruToken#getApplicationKey must never be accessed outside DriveThru/security integration (ADR-023)")
                .allowEmptyShould(true)
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }
}
