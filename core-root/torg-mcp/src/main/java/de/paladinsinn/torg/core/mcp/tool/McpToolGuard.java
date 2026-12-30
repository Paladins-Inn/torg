/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpConfirmation;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.mcp.security.McpCallers;
import de.paladinsinn.torg.core.mcp.security.McpRateLimiter;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.BiFunction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Guards every call of an MCP tool (ADR-070). In this order it checks the access rule and the switches, the rate limit
 * of the writes, and the confirmation of a destructive tool; then it calls the tool and maps its failure to a tool
 * result with a stable code. It records the meters of every call and logs every call of a writing tool with the tool,
 * the kind of the caller, its profile, and the outcome, never with the arguments. A tool without a rule is refused.
 */
@Slf4j
public class McpToolGuard {
    private final McpAccessRegistry rules;
    private final McpToolAccess access;
    private final McpRateLimiter limiter;
    private final McpToolErrors errors;
    private final McpMetrics metrics;
    private final McpCallers callers;
    private final Clock clock;

    /**
     * @param rules   the access rules of the tools.
     * @param access  the decision about the access.
     * @param limiter the rate limiter of the writes.
     * @param errors  the mapping of the failures.
     * @param metrics the meters.
     * @param callers the resolution of the caller outside an MCP request of the filter chain.
     * @param clock   the clock of the durations.
     */
    public McpToolGuard(final McpAccessRegistry rules, final McpToolAccess access, final McpRateLimiter limiter,
                        final McpToolErrors errors, final McpMetrics metrics, final McpCallers callers,
                        final Clock clock) {
        this.rules = rules;
        this.access = access;
        this.limiter = limiter;
        this.errors = errors;
        this.metrics = metrics;
        this.callers = callers;
        this.clock = clock;
    }

    /**
     * Calls a tool through the guard.
     *
     * @param tool     the name of the tool.
     * @param context  the transport context of the call.
     * @param request  the call.
     * @param delegate the handler of the tool.
     * @return the result of the tool, or a result with {@code isError} and a stable code.
     */
    public CallToolResult call(final String tool, final McpTransportContext context, final CallToolRequest request,
                               final BiFunction<McpTransportContext, CallToolRequest, CallToolResult> delegate) {
        Instant start = clock.instant();
        McpCaller caller = caller(context);
        Optional<McpAccessRule> rule = rules.find(tool);
        CallToolResult result;
        String outcome = McpMetrics.SUCCESS;
        try {
            McpAccessRule known = rule.orElseThrow(McpToolException::denied);
            check(known, caller, request);
            result = delegate.apply(context, request);
            if (Boolean.TRUE.equals(result.isError())) {
                // Spring AI answered an exception that torg-mcp did not translate; its text may carry anything.
                log.atWarn().addKeyValue("event.action", "mcp-tool-failure").addKeyValue("mcp.tool", tool)
                        .log("An MCP tool answered an untranslated failure.");
                outcome = McpErrorCode.ERROR.getCode();
                result = errors.toResult(new McpToolException(McpErrorCode.ERROR));
            }
        } catch (RuntimeException failure) {
            McpToolException translated = errors.translate(failure);
            outcome = translated.getCode().getCode();
            result = errors.toResult(translated);
        }
        metrics.toolCall(tool, outcome, caller.kind(), Duration.between(start, clock.instant()));
        if (rule.isPresent() && rule.get().write()) {
            metrics.write(tool, outcome);
            log.atInfo().addKeyValue("event.action", "mcp-tool").addKeyValue("event.outcome", outcome)
                    .addKeyValue("mcp.tool", tool).addKeyValue("mcp.caller", caller.kind().getTag())
                    .addKeyValue("user.id", caller.activeProfileId().map(Object::toString).orElse(""))
                    .log("MCP write tool called.");
        } else {
            log.atDebug().addKeyValue("event.action", "mcp-tool").addKeyValue("event.outcome", outcome)
                    .addKeyValue("mcp.tool", tool).addKeyValue("mcp.caller", caller.kind().getTag())
                    .log("MCP tool called.");
        }
        return result;
    }

    private void check(final McpAccessRule rule, final McpCaller caller, final CallToolRequest request) {
        Optional<McpErrorCode> refusal = access.refusal(rule, caller);
        if (refusal.isPresent()) {
            throw new McpToolException(refusal.get());
        }
        if (rule.write() && !limiter.tryAcquireWrite(caller)) {
            metrics.rateLimited(caller.kind(), McpMetrics.LIMIT_WRITE);
            throw new McpToolException(McpErrorCode.RATE_LIMITED);
        }
        if (rule.destructive()) {
            McpConfirmation.require(request.arguments(), rule.confirm());
        }
    }

    private McpCaller caller(final McpTransportContext context) {
        return McpCaller.from(context).orElseGet(() ->
                callers.resolve(SecurityContextHolder.getContext().getAuthentication(), "unknown"));
    }
}
