/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.security.McpSecurityChain;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The MCP chain of the DCIS accepts the API keys of the profiles and the bearer tokens of the REST API.
 */
class DcisMcpConfigurationTest {
    @Test
    @SuppressWarnings("unchecked")
    void theChainTakesTheApiKeysAndTheBearerTokens() {
        HttpSecurity http = mock(HttpSecurity.class);
        McpSecurityChainSupport support = mock(McpSecurityChainSupport.class);
        McpSecurityChain chain = mock(McpSecurityChain.class);
        ObjectProvider<JwtDecoder> decoders = mock(ObjectProvider.class);
        JwtDecoder decoder = mock(JwtDecoder.class);
        RoleGroupJwtAuthenticationConverter converter = mock(RoleGroupJwtAuthenticationConverter.class);
        ApiKeyAuthenticationFilterFactory apiKeys = mock(ApiKeyAuthenticationFilterFactory.class);
        SecurityFilterChain built = mock(SecurityFilterChain.class);
        when(decoders.getIfAvailable()).thenReturn(decoder);
        when(support.chain(http)).thenReturn(chain);
        when(chain.apiKeys(apiKeys)).thenReturn(chain);
        when(chain.bearer(decoder, converter)).thenReturn(chain);
        when(chain.build()).thenReturn(built);

        DcisMcpConfiguration configuration = new DcisMcpConfiguration();

        assertThat(configuration.dcisMcpSecurityFilterChain(http, support, decoders, converter, apiKeys))
                .isSameAs(built);
        assertThat(configuration.dcisMcpExceptionClassifier()).isInstanceOf(DcisMcpExceptionClassifier.class);
    }
}
