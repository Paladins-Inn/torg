/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;

/**
 * The meters of the MCP server (ADR-070). All tags are bounded: {@code tool} is a registered tool or {@code unknown},
 * {@code outcome} is {@code success} or an {@link de.paladinsinn.torg.core.mcp.api.McpErrorCode}, {@code caller} is an
 * {@link McpCallerKind}, and {@code limit} is {@code request} or {@code write}.
 */
public class McpMetrics {
    /** The timer of the tool calls. */
    public static final String TOOL_CALLS = "torg.mcp.tool.calls";
    /** The counter of the calls of writing tools. */
    public static final String WRITES = "torg.mcp.writes";
    /** The counter of the requests and writes refused by the rate limit. */
    public static final String RATE_LIMITED = "torg.mcp.rate.limited";
    /** The outcome of a successful call. */
    public static final String SUCCESS = "success";
    /** The tag of a limit of the requests. */
    public static final String LIMIT_REQUEST = "request";
    /** The tag of a limit of the writes. */
    public static final String LIMIT_WRITE = "write";

    private final MeterRegistry registry;
    private final McpAccessRegistry tools;

    /**
     * @param registry the meter registry.
     * @param tools    the registered tools, which bound the tag {@code tool}.
     */
    public McpMetrics(final MeterRegistry registry, final McpAccessRegistry tools) {
        this.registry = registry;
        this.tools = tools;
    }

    /**
     * Records a tool call.
     *
     * @param tool     the name of the tool.
     * @param outcome  {@link #SUCCESS} or the code of the failure.
     * @param caller   the kind of the caller.
     * @param duration the duration of the call.
     */
    public void toolCall(final String tool, final String outcome, final McpCallerKind caller,
                         final Duration duration) {
        Timer.builder(TOOL_CALLS).description("MCP tool calls")
                .tag("tool", toolTag(tool)).tag("outcome", outcome).tag("caller", caller.getTag())
                .register(registry).record(duration);
    }

    /**
     * Counts a call of a writing tool.
     *
     * @param tool    the name of the tool.
     * @param outcome {@link #SUCCESS} or the code of the failure.
     */
    public void write(final String tool, final String outcome) {
        Counter.builder(WRITES).description("Calls of writing MCP tools")
                .tag("tool", toolTag(tool)).tag("outcome", outcome).register(registry).increment();
    }

    /**
     * Counts a refusal by the rate limit.
     *
     * @param caller the kind of the caller.
     * @param limit  {@link #LIMIT_REQUEST} or {@link #LIMIT_WRITE}.
     */
    public void rateLimited(final McpCallerKind caller, final String limit) {
        Counter.builder(RATE_LIMITED).description("MCP requests and writes refused by the rate limit")
                .tag("caller", caller.getTag()).tag("limit", limit).register(registry).increment();
    }

    private String toolTag(final String tool) {
        return tools.find(tool).isPresent() ? tool : "unknown";
    }
}
