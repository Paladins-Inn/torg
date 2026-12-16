/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The browser UI CORS source of {@link TorgCodexSecurityConfig} leaves the API, actuator, and OpenAPI endpoints
 * alone, also below a servlet context path, and restricts every other route (ADR-023).
 */
class UiCorsConfigurationSourceTest {

    @SuppressWarnings("unchecked")
    private final TorgCodexSecurityConfig config = new TorgCodexSecurityConfig(
            mock(ObjectProvider.class), mock(ObjectProvider.class), mock(ObjectProvider.class));

    @Test
    void barePrefixesAndContextRelativeNonBrowserEndpointsHaveNoUiCorsPolicy() {
        CorsConfigurationSource source = source(List.of());

        assertThat(source.getCorsConfiguration(request(null, "/api"))).isNull();
        assertThat(source.getCorsConfiguration(request(null, "/actuator"))).isNull();
        assertThat(source.getCorsConfiguration(request("/codex", "/codex/api/spells"))).isNull();
        assertThat(source.getCorsConfiguration(request("", "/v3/api-docs"))).isNull();
    }

    @Test
    void browserRoutesGetTheRestrictiveUiPolicy() {
        CorsConfigurationSource source = source(List.of("https://torg.example"));

        CorsConfiguration outsideContext = source.getCorsConfiguration(request("/codex", "/spells"));
        CorsConfiguration belowContext = source.getCorsConfiguration(request("/codex", "/codex/spells"));

        assertThat(outsideContext).isNotNull();
        assertThat(outsideContext.getAllowedOrigins()).containsExactly("https://torg.example");
        assertThat(outsideContext.getAllowedMethods()).containsExactly("GET", "HEAD", "POST", "OPTIONS");
        assertThat(outsideContext.getAllowCredentials()).isTrue();
        assertThat(belowContext).isNotNull();
    }

    private CorsConfigurationSource source(final List<String> origins) {
        WebCorsProperties properties = new WebCorsProperties();
        properties.setAllowedOrigins(origins);
        return config.uiCorsConfigurationSource(properties);
    }

    private static MockHttpServletRequest request(final String contextPath, final String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri) {
            @Override
            public String getContextPath() {
                return contextPath;
            }
        };
        return request;
    }
}
