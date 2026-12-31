/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;

import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The MCP tools of the Torg Codex are a thin inbound adapter (ADR-005, ADR-019, ADR-070, constitution V): they live in
 * the package {@code mcp}, use the driving ports and the mappers of the REST API, reach the censoring only through
 * {@code CurrentUserCensorFactory}, and never derive ownership, read authorities, or touch the persistence.
 */
class McpAdapterArchitectureTest {
    private static final String MCP = "de.paladinsinn.torg.codex.mcp..";
    /** The only classes of {@code api.security} that the tools may use. */
    private static final Set<String> ALLOWED_SECURITY = Set.of(
            "de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory",
            "de.paladinsinn.torg.codex.api.security.CodexMcpReaderOwnership",
            "de.paladinsinn.torg.codex.api.security.CodexMcpLibraries$State",
            "de.paladinsinn.torg.codex.api.security.CodexMcpCallers");

    @Test
    void everyToolLivesInTheMcpPackage() {
        methods().that().areAnnotatedWith(McpTool.class).should().beDeclaredInClassesThat().resideInAPackage(MCP)
                .as("MCP tools live in de.paladinsinn.torg.codex.mcp (ADR-070)")
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void theToolsNeverDeriveOwnershipNorTouchThePersistence() {
        noClasses().that().resideInAPackage(MCP).should().dependOnClassesThat()
                .haveSimpleName("ProductOwnershipResolver")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.security.core.GrantedAuthority")
                .orShould().dependOnClassesThat().resideInAnyPackage("de.paladinsinn.torg.codex.data..",
                        "jakarta.persistence..", "org.springframework.data..")
                .as("MCP tools use the driving ports and the single censoring mechanism only (constitution V)")
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void theToolsUseOnlyTheCensorFactoryAndTheCallerStateOfApiSecurity() {
        noClasses().that().resideInAPackage(MCP).should().dependOnClassesThat(
                        com.tngtech.archunit.base.DescribedPredicate.describe(
                                "api.security outside the allowed classes",
                                (JavaClass target) -> target.getPackageName()
                                        .equals("de.paladinsinn.torg.codex.api.security")
                                        && !ALLOWED_SECURITY.contains(target.getName())))
                .as("MCP tools reach api.security only through the censor factory, the library state, and the policies")
                .check(ArchitectureTestSupport.IMPORTED_CLASSES);
    }

    @Test
    void theReaderToolsCensorThroughTheFactory() {
        JavaClass reader = ArchitectureTestSupport.IMPORTED_CLASSES
                .get("de.paladinsinn.torg.codex.mcp.CodexReaderTools");

        assertThat(reader.getDirectDependenciesFromSelf()).anyMatch(dependency ->
                dependency.getTargetClass().getSimpleName().equals("CurrentUserCensorFactory"));
    }
}
