/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * The domain of Core Earth News stays free of frameworks and of the other systems (ADR-005, ADR-065).
 */
@AnalyzeClasses(packages = "de.paladinsinn.torg.cen.domain", importOptions = ImportOption.DoNotIncludeTests.class)
class CenDomainArchitectureTest {
    @ArchTest
    static final ArchRule NO_FRAMEWORKS = noClasses().should().dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "jakarta.persistence..", "org.hibernate..",
                    "de.paladinsinn.torg.dcis..", "de.paladinsinn.torg.codex..");
}
