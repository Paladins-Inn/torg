/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.autoconfigure;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServer.StatelessSyncSpecification;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * The second URL of the MCP server for callers with a bearer token, {@code /mcp/sso} by default (ADR-070). It is a
 * second stateless server of the MCP SDK with its own transport and the same guarded tools, the same customizers, and
 * the same options as the server of Spring AI at {@code /mcp}. Only the security filter chain tells the two URLs apart.
 * It is no bean of the types of the SDK, so that Spring AI still finds exactly one transport and one server.
 */
public class McpSsoServer implements DisposableBean {
    private final WebMvcStatelessServerTransport transport;
    private final McpStatelessSyncServer server;

    /**
     * @param endpoint             the path of the URL.
     * @param jsonMapper           the JSON mapper of the MCP server of Spring AI.
     * @param properties           the options of the MCP server of Spring AI.
     * @param tools                the guarded tools.
     * @param transportCustomizers the customizers of the transports, for example the validator of {@code Origin}.
     * @param serverCustomizers    the customizers of the servers, for example the list filter.
     */
    public McpSsoServer(final String endpoint, final McpJsonMapper jsonMapper, final McpServerProperties properties,
                        final List<SyncToolSpecification> tools,
                        final List<McpServerCustomizer<WebMvcStatelessServerTransport.Builder>> transportCustomizers,
                        final List<McpServerCustomizer<StatelessSyncSpecification>> serverCustomizers) {
        WebMvcStatelessServerTransport.Builder transportBuilder = WebMvcStatelessServerTransport.builder()
                .jsonMapper(jsonMapper).messageEndpoint(endpoint);
        transportCustomizers.forEach(customizer -> customizer.customize(transportBuilder));
        this.transport = transportBuilder.build();
        StatelessSyncSpecification serverBuilder = McpServer.sync(transport)
                .serverInfo(McpSchema.Implementation.builder(properties.getName(), properties.getVersion()).build())
                .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build())
                .instructions(properties.getInstructions())
                .requestTimeout(properties.getRequestTimeout())
                .immediateExecution(true)
                .tools(tools);
        serverCustomizers.forEach(customizer -> customizer.customize(serverBuilder));
        this.server = serverBuilder.build();
    }

    /**
     * @return the routes of the URL.
     */
    public RouterFunction<ServerResponse> routerFunction() {
        return transport.getRouterFunction();
    }

    /**
     * @return the tools of the URL.
     */
    public List<McpSchema.Tool> listTools() {
        return server.listTools();
    }

    @Override
    public void destroy() {
        server.close();
    }
}
