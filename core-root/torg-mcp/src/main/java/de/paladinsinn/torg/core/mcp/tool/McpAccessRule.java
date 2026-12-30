/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import java.util.List;
import java.util.Objects;

/**
 * The access rule of a registered MCP tool (ADR-070), read from {@link McpAccess} or registered by an application for a
 * tool specification of its own.
 *
 * @param tool      the name of the tool.
 * @param audience  the callers that may call the tool at all.
 * @param roles     the roles of which the caller needs one; empty for no role check.
 * @param policies  the names of the policies that MUST all permit the caller.
 * @param write     whether the tool changes data.
 * @param confirm   the name of the argument that identifies the target of a destructive tool; empty if not destructive.
 * @param group     the group of the tool; empty for none.
 * @param openWorld whether the tool reaches systems outside the application.
 */
public record McpAccessRule(String tool, McpAudience audience, List<String> roles, List<String> policies,
                            boolean write, String confirm, String group, boolean openWorld) {
    /**
     * Validates the rule.
     */
    public McpAccessRule {
        Objects.requireNonNull(tool, "tool");
        Objects.requireNonNull(audience, "audience");
        roles = List.copyOf(roles);
        policies = List.copyOf(policies);
        Objects.requireNonNull(confirm, "confirm");
        Objects.requireNonNull(group, "group");
    }

    /**
     * @param tool   the name of the tool.
     * @param access the annotation of the tool method.
     * @return the rule of the annotation.
     */
    public static McpAccessRule of(final String tool, final McpAccess access) {
        return new McpAccessRule(tool, access.value(), List.of(access.roles()), List.of(access.policies()),
                access.write(), access.confirm(), access.group(), access.openWorld());
    }

    /**
     * @return whether the tool is destructive and needs a confirmation.
     */
    public boolean destructive() {
        return !confirm.isEmpty();
    }
}
