/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.tool.McpMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves the caller of an MCP request after its authentication and counts the request against the rate limit of the
 * caller (ADR-070). It stores the caller in the attribute {@link McpCaller#CONTEXT_KEY} of the request, from where the
 * transport hands it to the tools. A request over the limit answers 429 with {@code Retry-After}. The client address
 * is the remote address of the request; behind an ingress, the application sets {@code server.forward-headers-strategy}
 * so that only the ingress may name the client.
 */
@Slf4j
public class McpRateLimitFilter extends OncePerRequestFilter {
    private final McpCallers callers;
    private final McpRateLimiter limiter;
    private final McpMetrics metrics;

    /**
     * @param callers the resolution of the caller.
     * @param limiter the rate limiter.
     * @param metrics the meters.
     */
    public McpRateLimitFilter(final McpCallers callers, final McpRateLimiter limiter, final McpMetrics metrics) {
        this.callers = callers;
        this.limiter = limiter;
        this.metrics = metrics;
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        McpCaller caller = callers.resolve(SecurityContextHolder.getContext().getAuthentication(),
                request.getRemoteAddr());
        if (!limiter.tryAcquire(caller)) {
            metrics.rateLimited(caller.kind(), McpMetrics.LIMIT_REQUEST);
            log.atInfo().addKeyValue("event.action", "mcp-rate-limited")
                    .addKeyValue("mcp.caller", caller.kind().getTag())
                    .log("MCP request over the rate limit refused.");
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(limiter.retryAfterSeconds()));
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        request.setAttribute(McpCaller.CONTEXT_KEY, caller);
        chain.doFilter(request, response);
    }
}
