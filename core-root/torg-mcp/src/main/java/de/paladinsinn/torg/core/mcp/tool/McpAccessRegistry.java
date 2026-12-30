/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The access rules of the MCP tools by their names, and the guarded tools (ADR-070). torg-mcp fills the rules from the
 * {@code @McpAccess} annotations of the tool beans; an application registers the rule of a tool specification that it
 * builds itself. A tool without a rule is refused and hidden, and the application does not start.
 */
public class McpAccessRegistry {
    private final Map<String, McpAccessRule> rules = new ConcurrentHashMap<>();
    private final Map<String, McpSchema.Tool> tools = new ConcurrentHashMap<>();

    /**
     * Registers the rule of a tool.
     *
     * @param rule the rule.
     * @throws IllegalStateException if another rule has the same tool name.
     */
    public void register(final McpAccessRule rule) {
        McpAccessRule old = rules.putIfAbsent(rule.tool(), rule);
        if (old != null && !old.equals(rule)) {
            throw new IllegalStateException("The MCP tool " + rule.tool() + " has two different access rules.");
        }
    }

    /**
     * @param tool the name of the tool.
     * @return the rule of the tool; empty for an unknown tool.
     */
    public Optional<McpAccessRule> find(final String tool) {
        return Optional.ofNullable(rules.get(tool));
    }

    /**
     * Records a tool that the guard protects.
     *
     * @param tool the definition of the tool.
     */
    void guarded(final McpSchema.Tool tool) {
        tools.put(tool.name(), tool);
    }

    /**
     * @return the tools that the guard protects.
     */
    public List<McpSchema.Tool> guardedTools() {
        return List.copyOf(tools.values());
    }
}
