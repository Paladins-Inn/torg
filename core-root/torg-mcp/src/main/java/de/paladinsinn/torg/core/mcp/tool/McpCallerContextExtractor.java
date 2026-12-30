/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.security.McpCallers;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import java.util.Map;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.function.ServerRequest;

/**
 * Hands the caller of an MCP request from the filter chain to the tools (ADR-070): it copies the caller from the
 * attributes of the request into the transport context, which the guard, the list filter, and the tools read. The
 * transport calls it in the thread of the request; without the attribute it resolves the caller from the security
 * context of that thread.
 */
public class McpCallerContextExtractor implements McpTransportContextExtractor<ServerRequest> {
    private final McpCallers callers;

    /**
     * @param callers the resolution of the caller without the attribute.
     */
    public McpCallerContextExtractor(final McpCallers callers) {
        this.callers = callers;
    }

    @Override
    public McpTransportContext extract(final ServerRequest request) {
        McpCaller caller = request.attribute(McpCaller.CONTEXT_KEY).filter(McpCaller.class::isInstance)
                .map(McpCaller.class::cast)
                .orElseGet(() -> callers.resolve(SecurityContextHolder.getContext().getAuthentication(),
                        request.servletRequest().getRemoteAddr()));
        return McpTransportContext.create(Map.of(McpCaller.CONTEXT_KEY, caller));
    }
}
