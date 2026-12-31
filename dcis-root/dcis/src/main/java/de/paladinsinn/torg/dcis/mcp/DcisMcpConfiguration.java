/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The wiring of the MCP server of the DCIS (ADR-070), with {@code torg.mcp.enabled=true}. The filter chain of
 * {@code /mcp} and {@code /mcp/sso} comes before the chains of the REST API and of the web UI. It accepts the same
 * credentials as the REST API: the API keys of the user profiles in the header {@code X-API-Key} (ADR-061, ADR-064)
 * and the bearer tokens with the converter of torg-security. Without an identity provider, {@code /mcp/sso} answers 401
 * to every caller.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "torg.mcp", name = "enabled", havingValue = "true")
public class DcisMcpConfiguration {
    /**
     * @param http      the security builder.
     * @param support   the chain builder of torg-mcp.
     * @param decoders  the JWT decoder, if an issuer is configured; it checks the audience like the REST API.
     * @param converter the converter of validated tokens of torg-security; it resolves the shared user profile.
     * @param apiKeys   the filter of the API keys of the user profiles of torg-security.
     * @return the security filter chain of the MCP server.
     */
    @Bean
    @Order(0)
    public SecurityFilterChain dcisMcpSecurityFilterChain(final HttpSecurity http,
                                                          final McpSecurityChainSupport support,
                                                          final ObjectProvider<JwtDecoder> decoders,
                                                          final RoleGroupJwtAuthenticationConverter converter,
                                                          final ApiKeyAuthenticationFilterFactory apiKeys) {
        return support.chain(http).apiKeys(apiKeys).bearer(decoders.getIfAvailable(), converter).build();
    }

    /**
     * @return the mapping of the exceptions of the DCIS use cases to the results of the tools.
     */
    @Bean
    public McpExceptionClassifier dcisMcpExceptionClassifier() {
        return new DcisMcpExceptionClassifier();
    }
}
