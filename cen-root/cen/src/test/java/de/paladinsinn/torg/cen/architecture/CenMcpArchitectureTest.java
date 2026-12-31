/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

/**
 * The MCP tools of Core Earth News are a thin inbound adapter (ADR-005, ADR-070): they use only the driving ports and the
 * factories of the callers, never the persistence, the services, or the web UI; every tool carries its access rule;
 * and nothing else of CEN depends on them.
 */
class CenMcpArchitectureTest {
    private static final String MCP = "de.paladinsinn.torg.cen.mcp..";
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.cen");

    @Test
    void theToolsUseOnlyTheDrivingPortsAndNeverThePersistence() {
        noClasses().that().resideInAPackage(MCP)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.cen.data..",
                        "de.paladinsinn.torg.cen.application.service..",
                        "de.paladinsinn.torg.cen.application.port.out..",
                        "de.paladinsinn.torg.cen.web..",
                        "de.paladinsinn.torg.cen.ai..",
                        "jakarta.persistence..",
                        "org.springframework.data..",
                        "org.springframework.transaction..")
                .because("ADR-070: a tool is thin like a controller and calls only driving ports")
                .check(CLASSES);
    }

    @Test
    void everyToolHasItsAccessRuleAndLivesInTheMcpPackage() {
        methods().that().areAnnotatedWith(McpTool.class)
                .should().beAnnotatedWith(McpAccess.class)
                .andShould().beDeclaredInClassesThat().resideInAPackage(MCP)
                .andShould().notBeAnnotatedWith(Transactional.class)
                .check(CLASSES);
        noMethods().that().areAnnotatedWith(McpAccess.class)
                .should().notBeAnnotatedWith(McpTool.class)
                .check(CLASSES);
    }

    @Test
    void nothingElseOfCenUsesTheTools() {
        noClasses().that().resideOutsideOfPackage(MCP)
                .should().dependOnClassesThat().resideInAPackage(MCP)
                .check(CLASSES);
    }
}
