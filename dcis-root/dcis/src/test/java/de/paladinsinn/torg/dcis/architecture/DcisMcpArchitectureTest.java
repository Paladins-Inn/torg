/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.architecture;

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
 * The MCP tools of the DCIS are a thin inbound adapter (ADR-005, ADR-070): they use only the driving ports, the
 * mappers and DTOs of the REST API, and the factories of the callers; every tool carries its access rule; and nothing
 * else of the DCIS depends on them.
 */
class DcisMcpArchitectureTest {
    private static final String MCP = "de.paladinsinn.torg.dcis.mcp..";
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.dcis");

    @Test
    void theToolsUseOnlyTheDrivingPortsAndNeverThePersistence() {
        noClasses().that().resideInAPackage(MCP)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "de.paladinsinn.torg.dcis.data..",
                        "de.paladinsinn.torg.dcis.application.service..",
                        "de.paladinsinn.torg.dcis.application.port.out..",
                        "de.paladinsinn.torg.dcis.web..",
                        "de.paladinsinn.torg.dcis.api.controller..",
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
    void nothingElseOfTheDcisUsesTheTools() {
        noClasses().that().resideOutsideOfPackage(MCP)
                .should().dependOnClassesThat().resideInAPackage(MCP)
                .check(CLASSES);
    }
}
