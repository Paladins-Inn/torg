/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * The API of torg-mcp for the tools of the applications stays free of the implementation (ADR-070), and torg-mcp
 * depends on no application.
 */
@AnalyzeClasses(packages = "de.paladinsinn.torg.core.mcp", importOptions = ImportOption.DoNotIncludeTests.class)
class McpArchitectureTest {
    @ArchTest
    static final ArchRule API_IS_FREE_OF_THE_IMPLEMENTATION = noClasses()
            .that().resideInAPackage("..core.mcp.api..")
            .should().dependOnClassesThat().resideInAnyPackage("..core.mcp.tool..", "..core.mcp.security..",
                    "..core.mcp.autoconfigure..");

    @ArchTest
    static final ArchRule NO_APPLICATION = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex..",
                    "de.paladinsinn.torg.dcis..", "de.paladinsinn.torg.cen..");
}
