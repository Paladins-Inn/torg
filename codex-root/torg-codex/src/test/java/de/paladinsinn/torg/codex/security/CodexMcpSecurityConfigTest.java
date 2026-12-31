/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.security.ApiKeyAuthenticationFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * The building blocks of the MCP chain of the Torg Codex that the integration tests do not reach one by one: only the
 * DriveThruRPG key reaches its authentication filter, the policies and the classifier are beans, and the MCP paths have
 * no UI CORS policy (ADR-070).
 */
class CodexMcpSecurityConfigTest {
    private final ApiKeyAuthenticationFilter delegate = mock(ApiKeyAuthenticationFilter.class);
    private final CodexMcpSecurityConfig.DriveThruKeyFilter filter =
            new CodexMcpSecurityConfig.DriveThruKeyFilter(delegate);

    @Test
    void onlyTheDriveThruKeyReachesItsFilter() throws Exception {
        MockHttpServletRequest key = new MockHttpServletRequest("POST", "/mcp");
        key.addHeader(HttpHeaders.AUTHORIZATION, ApiKeyAuthenticationFilter.API_KEY_PREFIX + "synthetic");
        FilterChain chain = new MockFilterChain();
        filter.doFilter(key, new MockHttpServletResponse(), chain);
        verify(delegate).doFilter(any(), any(), any());

        ApiKeyAuthenticationFilter untouched = mock(ApiKeyAuthenticationFilter.class);
        var other = new CodexMcpSecurityConfig.DriveThruKeyFilter(untouched);
        for (String header : new String[] {null, "Bearer token"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
            if (header != null) {
                request.addHeader(HttpHeaders.AUTHORIZATION, header);
            }
            MockFilterChain passed = new MockFilterChain();
            other.doFilter(request, new MockHttpServletResponse(), passed);
            assertThat(passed.getRequest()).isNotNull();
        }
        verifyNoInteractions(untouched);
    }

    @Test
    void thePoliciesAndTheClassifierAreBeans() {
        CodexMcpSecurityConfig config = new CodexMcpSecurityConfig();

        assertThat(List.of(config.codexMcpEditorialPolicy().name(), config.codexMcpAdminPolicy().name(),
                config.codexMcpChiefEditorOrAdminPolicy().name()))
                .containsExactly("codex-editorial", "codex-admin", "codex-chief-editor-or-admin");
        assertThat(config.codexMcpCallerClassifier().classify(new TestingAuthenticationToken("other", ""))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/mcp", "/mcp/sso", "/.well-known/oauth-protected-resource/mcp/sso"})
    @SuppressWarnings("unchecked")
    void theMcpPathsHaveNoUiCorsPolicy(final String path) {
        WebCorsProperties properties = new WebCorsProperties();
        properties.setAllowedOrigins(List.of("https://torg.example"));
        CorsConfigurationSource source = new TorgCodexSecurityConfig(mock(ObjectProvider.class),
                mock(ObjectProvider.class), mock(ObjectProvider.class)).uiCorsConfigurationSource(properties);

        assertThat(source.getCorsConfiguration(new MockHttpServletRequest("POST", path))).isNull();
        assertThat(source.getCorsConfiguration(new MockHttpServletRequest("GET", "/.well-known/security.txt")))
                .isNotNull();
    }
}
