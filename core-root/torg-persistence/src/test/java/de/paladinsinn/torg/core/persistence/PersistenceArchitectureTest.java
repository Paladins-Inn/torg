/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.nameStartingWith;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The rules of the core module torg-persistence (ADR-004, ADR-033, ADR-049, ADR-066). */
class PersistenceArchitectureTest {
    private static final String ROOT = "de.paladinsinn.torg.core.persistence";
    private static final String HISTORY = ROOT + ".history..";
    private static final String CHANGELOG = ROOT + ".changelog..";
    private static final JavaClasses MODULE = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);

    /** ADR-066: torg-security depends on this module, never the other way round. */
    @Test
    void theModuleKnowsNoSystemAndNoOtherAdapterOfTheCore() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.codex..", "de.paladinsinn.torg.dcis..", "de.paladinsinn.torg.cen..",
                        "de.paladinsinn.torg.torgen..", "de.paladinsinn.torg.core.security..",
                        "de.paladinsinn.torg.core.content..", "de.paladinsinn.torg.core.notifications..",
                        "org.springframework.security..", "liquibase..")
                .check(MODULE);
    }

    /** ADR-049, ADR-066: JPA and Envers serve the change log only, not the connection pools and transactions. */
    @Test
    void onlyTheChangeLogUsesJpa() {
        noClasses().that().resideOutsideOfPackage(HISTORY)
                .and().doNotBelongToAnyOf(TorgHistoryAutoConfiguration.class)
                .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "org.hibernate..")
                .check(MODULE);
        noClasses().that().resideInAPackage(ROOT + ".history.web..")
                .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "org.hibernate..",
                        "org.springframework..")
                .check(MODULE);
        noClasses().that().resideInAPackage(ROOT + ".history")
                .should().dependOnClassesThat().resideInAPackage(ROOT + ".history.web..")
                .check(MODULE);
        noClasses().that().resideInAPackage(HISTORY)
                .should().dependOnClassesThat().resideInAPackage(ROOT)
                .check(MODULE);
    }

    /**
     * ADR-004: reading by JDBC instead of JPA is the exception for the table of Liquibase. Only the package
     * {@code changelog} may do it (the auto-configuration hands it the data source), and it only reads.
     */
    @Test
    void onlyTheOverviewOfTheDatabaseChangesReadsByJdbc() {
        noClasses().that().resideOutsideOfPackage(CHANGELOG)
                .and().doNotBelongToAnyOf(TorgChangelogAutoConfiguration.class)
                .should().dependOnClassesThat().resideInAPackage("org.springframework.jdbc.core..")
                .orShould().dependOnClassesThat().belongToAnyOf(Statement.class, ResultSet.class)
                .check(MODULE);
        noClasses().that().resideInAPackage(CHANGELOG)
                .should().dependOnClassesThat().resideInAnyPackage(ROOT, HISTORY)
                .orShould().dependOnClassesThat().belongToAnyOf(Connection.class, Statement.class)
                .orShould().callMethodWhere(target(owner(resideInAPackage("org.springframework.jdbc.core..")))
                        .and(target(not(nameStartingWith("query")))))
                .check(MODULE);
    }
}
