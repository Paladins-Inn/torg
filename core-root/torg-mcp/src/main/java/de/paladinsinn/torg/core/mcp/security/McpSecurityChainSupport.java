/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import de.paladinsinn.torg.core.mcp.tool.McpMetrics;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.Getter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.server.resource.OAuth2ProtectedResourceMetadata;
import org.springframework.security.web.util.UrlUtils;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The bean from which an application builds the security filter chain of its MCP server (ADR-070):
 * {@code support.chain(http).apiKeys(factory).bearer(decoder, converter).build()}. It knows the URLs, the allowed
 * origins, the rate limiter, and the protected resource metadata (RFC 9728) of the URL for callers with a bearer token.
 */
@Getter
public class McpSecurityChainSupport {
    /** The path of the protected resource metadata (RFC 9728) without the path of the resource. */
    public static final String METADATA_PATH = "/.well-known/oauth-protected-resource";

    /** The path of the URL for anonymous callers and API keys. */
    private final String mcpEndpoint;
    /** The path of the URL for callers with a bearer token. */
    private final String ssoEndpoint;
    /** The allowed values of the header {@code Origin}. */
    private final List<String> allowedOrigins;
    /** The resolution of the caller. */
    private final McpCallers callers;
    /** The rate limiter. */
    private final McpRateLimiter limiter;
    /** The meters. */
    private final McpMetrics metrics;
    /** The authorisation servers of the protected resource metadata. */
    private final List<String> authorizationServers;
    /** The scopes of the protected resource metadata. */
    private final List<String> scopes;

    /**
     * @param properties  the options of the MCP server.
     * @param mcpEndpoint the path of the URL of Spring AI for anonymous callers and API keys.
     * @param issuer      the issuer of the bearer tokens, the authorisation server if the options name none;
     *                    {@code null} without one.
     * @param callers     the resolution of the caller.
     * @param limiter     the rate limiter.
     * @param metrics     the meters.
     */
    public McpSecurityChainSupport(final TorgMcpProperties properties, final String mcpEndpoint, final String issuer,
                                   final McpCallers callers, final McpRateLimiter limiter, final McpMetrics metrics) {
        this.mcpEndpoint = mcpEndpoint;
        this.ssoEndpoint = properties.getSso().getEndpoint();
        this.allowedOrigins = List.copyOf(properties.getAllowedOrigins());
        this.callers = callers;
        this.limiter = limiter;
        this.metrics = metrics;
        this.authorizationServers = !properties.getAuthorizationServers().isEmpty()
                ? List.copyOf(properties.getAuthorizationServers())
                : issuer == null ? List.of() : List.of(issuer);
        this.scopes = List.copyOf(properties.getScopes());
    }

    /**
     * @param http the security builder of the chain.
     * @return the builder of the MCP chain of the application.
     */
    public McpSecurityChain chain(final HttpSecurity http) {
        return new McpSecurityChain(http, this);
    }

    /**
     * @param request a request of the MCP server.
     * @return the URL of the protected resource metadata of the URL for callers with a bearer token, for the parameter
     *         {@code resource_metadata} of the header {@code WWW-Authenticate}.
     */
    public String resourceMetadataUrl(final HttpServletRequest request) {
        return UriComponentsBuilder.fromUriString(UrlUtils.buildFullRequestUrl(request))
                .replacePath(request.getContextPath() + METADATA_PATH + ssoEndpoint)
                .replaceQuery(null).fragment(null).build().toUriString();
    }

    /**
     * Completes the protected resource metadata; Spring Security derives the resource from the path of the request.
     *
     * @param metadata the builder of the metadata.
     */
    public void customizeMetadata(final OAuth2ProtectedResourceMetadata.Builder metadata) {
        authorizationServers.forEach(metadata::authorizationServer);
        scopes.forEach(metadata::scope);
        metadata.tlsClientCertificateBoundAccessTokens(false);
    }
}
