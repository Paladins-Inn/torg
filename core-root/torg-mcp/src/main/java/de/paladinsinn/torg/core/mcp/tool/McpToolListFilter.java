/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpSyncListFilter;
import io.modelcontextprotocol.spec.McpSchema;

/**
 * Hides the MCP tools in {@code tools/list} that the caller may not call (ADR-070), with the same rules as the guard. A
 * hidden tool called by name is still refused by the guard; the filter only keeps the list short and clear. A tool
 * without a rule is hidden.
 */
public class McpToolListFilter implements McpSyncListFilter<McpSchema.Tool> {
    private final McpAccessRegistry rules;
    private final McpToolAccess access;

    /**
     * @param rules  the access rules of the tools.
     * @param access the decision about the access.
     */
    public McpToolListFilter(final McpAccessRegistry rules, final McpToolAccess access) {
        this.rules = rules;
        this.access = access;
    }

    @Override
    public boolean isVisible(final McpTransportContext context, final McpSchema.Tool tool) {
        McpCaller caller = McpCaller.from(context)
                .orElseGet(() -> new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:unknown"));
        return rules.find(tool.name()).map(rule -> access.refusal(rule, caller).isEmpty()).orElse(false);
    }
}
