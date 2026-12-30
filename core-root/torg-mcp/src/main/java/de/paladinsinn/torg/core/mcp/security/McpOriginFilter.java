/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import io.modelcontextprotocol.server.transport.HeaderAccessor;
import io.modelcontextprotocol.server.transport.ServerTransportSecurityException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses an MCP request whose header {@code Origin} is not allowed, before any authentication (ADR-070). It protects
 * the MCP server against DNS rebinding and against web pages that call it from a browser. A request without the header
 * passes, as MCP clients outside a browser send none. The transport of the MCP SDK checks the same list again.
 */
@Slf4j
public class McpOriginFilter extends OncePerRequestFilter {
    private final DefaultServerTransportSecurityValidator validator;

    /**
     * @param allowedOrigins the allowed values of the header; a value MAY end with {@code :*} for any port.
     */
    public McpOriginFilter(final List<String> allowedOrigins) {
        this.validator = validator(allowedOrigins);
    }

    /**
     * @param allowedOrigins the allowed values of the header {@code Origin}.
     * @return the validator of the MCP SDK for the values.
     */
    public static DefaultServerTransportSecurityValidator validator(final List<String> allowedOrigins) {
        return DefaultServerTransportSecurityValidator.builder().allowedOrigins(List.copyOf(allowedOrigins)).build();
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        try {
            validator.validate(new RequestHeaders(request));
        } catch (ServerTransportSecurityException refused) {
            log.atInfo().addKeyValue("event.action", "mcp-origin-refused")
                    .log("MCP request with a foreign Origin refused.");
            response.setStatus(refused.getStatusCode());
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * The headers of a servlet request for the validator of the MCP SDK.
     *
     * @param request the request.
     */
    record RequestHeaders(HttpServletRequest request) implements HeaderAccessor {
        @Override
        public List<String> getHeader(final String name) {
            return Collections.list(request.getHeaders(name));
        }

        @Override
        public List<String> getHeaderNames() {
            return Collections.list(request.getHeaderNames());
        }
    }
}
