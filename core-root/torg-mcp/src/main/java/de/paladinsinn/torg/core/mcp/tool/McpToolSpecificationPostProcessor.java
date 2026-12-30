/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * Puts the {@link McpToolGuard} in front of every tool of the MCP server (ADR-070): it wraps each bean that is a tool
 * specification or a list of them, as Spring AI builds them from the {@code @McpTool} methods. Both URLs of the server
 * use the wrapped specifications.
 */
public class McpToolSpecificationPostProcessor implements BeanPostProcessor {
    private final Supplier<McpToolGuard> guard;
    private final Supplier<McpAccessRegistry> rules;

    /**
     * @param guard the guard, resolved at the first call.
     * @param rules the registry that records the guarded tools.
     */
    public McpToolSpecificationPostProcessor(final Supplier<McpToolGuard> guard,
                                             final Supplier<McpAccessRegistry> rules) {
        this.guard = guard;
        this.rules = rules;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {
        if (bean instanceof SyncToolSpecification specification) {
            return guarded(specification);
        }
        if (bean instanceof List<?> list && !list.isEmpty()
                && list.stream().allMatch(SyncToolSpecification.class::isInstance)) {
            return list.stream().map(SyncToolSpecification.class::cast).map(this::guarded).toList();
        }
        return bean;
    }

    /**
     * @param specification a tool specification.
     * @return the specification whose handler calls the tool through the guard; unchanged if it already does.
     */
    SyncToolSpecification guarded(final SyncToolSpecification specification) {
        if (specification.callHandler() instanceof GuardedHandler) {
            return specification;
        }
        rules.get().guarded(specification.tool());
        return new SyncToolSpecification(specification.tool(),
                new GuardedHandler(specification.tool().name(), specification.callHandler(), guard));
    }

    /**
     * The handler of a guarded tool.
     *
     * @param tool     the name of the tool.
     * @param delegate the handler of the tool.
     * @param guard    the guard.
     */
    record GuardedHandler(String tool, BiFunction<McpTransportContext, CallToolRequest, CallToolResult> delegate,
                          Supplier<McpToolGuard> guard)
            implements BiFunction<McpTransportContext, CallToolRequest, CallToolResult> {
        @Override
        public CallToolResult apply(final McpTransportContext context, final CallToolRequest request) {
            return guard.get().call(tool, context, request, delegate);
        }
    }
}
