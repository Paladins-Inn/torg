/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpConfirmation;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.SmartInitializingSingleton;

/**
 * Stops the start of an application whose MCP tools break the rules of ADR-070: every guarded tool needs an access rule,
 * every policy of a rule needs a bean, and a destructive tool needs the arguments of its target and of the confirmation
 * in its input schema.
 */
public class McpToolVerifier implements SmartInitializingSingleton {
    private final McpAccessRegistry rules;
    private final McpToolAccess access;

    /**
     * @param rules  the access rules and the guarded tools.
     * @param access the decision about the access, which knows the policies.
     */
    public McpToolVerifier(final McpAccessRegistry rules, final McpToolAccess access) {
        this.rules = rules;
        this.access = access;
    }

    @Override
    public void afterSingletonsInstantiated() {
        rules.guardedTools().forEach(this::verify);
    }

    /**
     * @param tool a guarded tool.
     * @throws IllegalStateException if the tool breaks a rule.
     */
    void verify(final McpSchema.Tool tool) {
        McpAccessRule rule = rules.find(tool.name()).orElseThrow(() ->
                new IllegalStateException("The MCP tool " + tool.name() + " has no access rule."));
        rule.policies().stream().filter(name -> !access.knowsPolicy(name)).findFirst().ifPresent(name -> {
            throw new IllegalStateException("The MCP tool " + tool.name() + " names the unknown policy " + name + ".");
        });
        if (rule.destructive()) {
            Map<?, ?> properties = Objects.requireNonNullElse(tool.inputSchema(), Map.of())
                    .get("properties") instanceof Map<?, ?> map ? map : Map.of();
            if (!properties.containsKey(rule.confirm())
                    || !properties.containsKey(McpConfirmation.ARGUMENT)) {
                throw new IllegalStateException("The destructive MCP tool " + tool.name() + " needs the arguments "
                        + rule.confirm() + " and " + McpConfirmation.ARGUMENT + ".");
            }
        }
    }
}
