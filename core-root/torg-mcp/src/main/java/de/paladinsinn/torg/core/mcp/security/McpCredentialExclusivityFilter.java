/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses an MCP request with more than one credential with status 400 (ADR-070): more than one header
 * {@code Authorization}, or {@code Authorization} together with {@code X-API-Key}. A caller then never gets the
 * permissions of a credential that it did not mean to use.
 */
@Slf4j
public class McpCredentialExclusivityFilter extends OncePerRequestFilter {
    /** The header of the profile API keys (ADR-064). */
    public static final String API_KEY_HEADER = "X-API-Key";

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        int credentials = Collections.list(request.getHeaders(HttpHeaders.AUTHORIZATION)).size()
                + Collections.list(request.getHeaders(API_KEY_HEADER)).size();
        if (credentials > 1) {
            log.atInfo().addKeyValue("event.action", "mcp-credentials-refused")
                    .log("MCP request with more than one credential refused.");
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        chain.doFilter(request, response);
    }
}
