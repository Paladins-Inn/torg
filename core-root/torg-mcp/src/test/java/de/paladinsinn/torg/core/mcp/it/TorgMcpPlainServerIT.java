/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import de.paladinsinn.torg.core.mcp.autoconfigure.McpSsoServer;

/**
 * The MCP server of an application without an identity provider, without API keys, and without the second URL
 * (ADR-070): anonymous callers use {@code /mcp}, and the path of the second URL answers 401 without metadata.
 */
@SpringBootTest(classes = TestMcpApplication.Plain.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"torg.mcp.enabled=true", "torg.mcp.sso.enabled=false"})
class TorgMcpPlainServerIT {
    @LocalServerPort
    private int port;
    @Autowired
    private ApplicationContext context;

    @Test
    void anonymousCallersUseTheMcpUrl() {
        McpHttp mcp = new McpHttp("http://localhost:" + port);

        assertThat(mcp.toolNames("/mcp")).contains("whoami");
        assertThat(mcp.rpc("/mcp/sso", "tools/list", Map.of()).statusCode()).isEqualTo(401);
        assertThat(mcp.rpc("/mcp/sso", "tools/list", Map.of()).headers().firstValue("WWW-Authenticate")).isEmpty();
        assertThat(context.getBeansOfType(McpSsoServer.class)).isEmpty();
    }
}
