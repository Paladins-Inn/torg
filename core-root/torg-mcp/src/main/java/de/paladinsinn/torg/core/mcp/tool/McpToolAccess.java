/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Decides whether a caller may call an MCP tool (ADR-070), for the guard of the calls and for the list filter. A
 * switched-off tool answers {@link McpErrorCode#UNAVAILABLE}; every other refusal answers {@link McpErrorCode#DENIED}. An
 * unknown policy refuses the caller.
 */
public class McpToolAccess {
    private final TorgMcpProperties properties;
    private final Map<String, McpCallerPolicy> policies;

    /**
     * @param properties the options of the MCP server, with the switches.
     * @param policies   the policies of the application.
     */
    public McpToolAccess(final TorgMcpProperties properties, final List<McpCallerPolicy> policies) {
        this.properties = properties;
        this.policies = policies.stream().collect(Collectors.toUnmodifiableMap(McpCallerPolicy::name,
                Function.identity()));
    }

    /**
     * @param name the name of a policy.
     * @return whether the application has the policy.
     */
    public boolean knowsPolicy(final String name) {
        return policies.containsKey(name);
    }

    /**
     * @param rule   the rule of the tool.
     * @param caller the caller.
     * @return the code of the refusal; empty if the caller may call the tool.
     */
    public Optional<McpErrorCode> refusal(final McpAccessRule rule, final McpCaller caller) {
        if (rule.write() && !properties.getWrites().isEnabled() || !properties.groupEnabled(rule.group())) {
            return Optional.of(McpErrorCode.UNAVAILABLE);
        }
        boolean permitted = audience(rule.audience(), caller)
                && (!rule.write() || caller.activeProfileId().isPresent())
                && (rule.roles().isEmpty() || caller.hasAnyRole(rule.roles().toArray(String[]::new)))
                && rule.policies().stream().allMatch(name -> permits(name, caller));
        return permitted ? Optional.empty() : Optional.of(McpErrorCode.DENIED);
    }

    private boolean permits(final String name, final McpCaller caller) {
        McpCallerPolicy policy = policies.get(name);
        return policy != null && policy.permits(caller);
    }

    private static boolean audience(final McpAudience audience, final McpCaller caller) {
        return switch (audience) {
            case PUBLIC -> true;
            case AUTHENTICATED -> caller.authenticated();
            case PROFILE -> caller.activeProfileId().isPresent();
        };
    }
}
