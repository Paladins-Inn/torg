/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChain;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The MCP chain of CEN accepts the API keys of the profiles and the bearer tokens with an audience, and the policies
 * copy the rules of the editor area and of the admin pages.
 */
class CenMcpConfigurationTest {
    private final CenMcpConfiguration configuration = new CenMcpConfiguration();

    @SuppressWarnings("unchecked")
    private SecurityFilterChain chain(final JwtDecoder decoder, final MockEnvironment environment) {
        HttpSecurity http = mock(HttpSecurity.class);
        McpSecurityChainSupport support = mock(McpSecurityChainSupport.class);
        McpSecurityChain chain = mock(McpSecurityChain.class);
        ObjectProvider<JwtDecoder> decoders = mock(ObjectProvider.class);
        RoleGroupJwtAuthenticationConverter converter = mock(RoleGroupJwtAuthenticationConverter.class);
        ApiKeyAuthenticationFilterFactory apiKeys = mock(ApiKeyAuthenticationFilterFactory.class);
        SecurityFilterChain built = mock(SecurityFilterChain.class);
        when(decoders.getIfAvailable()).thenReturn(decoder);
        when(support.chain(http)).thenReturn(chain);
        when(chain.apiKeys(apiKeys)).thenReturn(chain);
        when(chain.bearer(decoder, converter)).thenReturn(chain);
        when(chain.build()).thenReturn(built);
        assertThat(configuration.cenMcpSecurityFilterChain(http, support, decoders, converter, apiKeys, environment))
                .isSameAs(built);
        return built;
    }

    @Test
    void theChainTakesTheApiKeysAndTheBearerTokensWithAnAudience() {
        MockEnvironment sso = new MockEnvironment();
        sso.setActiveProfiles(CenMcpConfiguration.SSO_PROFILE);
        chain(mock(JwtDecoder.class), sso.withProperty(CenMcpConfiguration.AUDIENCES + "[0]", "cen"));
        chain(mock(JwtDecoder.class), new MockEnvironment());
        chain(null, new MockEnvironment());

        MockEnvironment withoutAudience = new MockEnvironment();
        withoutAudience.setActiveProfiles(CenMcpConfiguration.SSO_PROFILE);
        assertThatThrownBy(() -> chain(mock(JwtDecoder.class), withoutAudience))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anAudienceIsAListOrACommaSeparatedValueAndNeverBlank() {
        assertThatCode(() -> CenMcpConfiguration.requireAudience(new MockEnvironment()
                .withProperty(CenMcpConfiguration.AUDIENCES, "cen,cen-mcp"))).doesNotThrowAnyException();
        assertThatThrownBy(() -> CenMcpConfiguration.requireAudience(new MockEnvironment()
                .withProperty(CenMcpConfiguration.AUDIENCES + "[0]", " "))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void thePoliciesCopyTheRulesOfTheEditorAreaAndOfTheAdminPages() {
        var editor = configuration.cenMcpEditorPolicy(
                new EditorCallerFactory(new FactionCatalogue(List.of("delphi-council"))));
        var admin = configuration.cenMcpAdminPolicy();
        McpCaller editorCaller = caller("ROLE_EDITOR_delphi-council");
        McpCaller adminCaller = caller("ROLE_ADMIN");
        McpCaller anonymous = new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:127.0.0.1");

        assertThat(editor.name()).isEqualTo(CenMcpPolicy.EDITOR);
        assertThat(admin.name()).isEqualTo(CenMcpPolicy.ADMIN);
        assertThat(editor.permits(editorCaller)).isTrue();
        assertThat(editor.permits(adminCaller)).isFalse();
        assertThat(editor.permits(anonymous)).isFalse();
        assertThat(admin.permits(adminCaller)).isTrue();
        assertThat(admin.permits(editorCaller)).isFalse();
        assertThat(admin.permits(anonymous)).isFalse();
        assertThat(configuration.cenMcpExceptionClassifier()).isInstanceOf(CenMcpExceptionClassifier.class);
    }

    @Test
    void aPolicyNeedsANameAndARule() {
        assertThatThrownBy(() -> new CenMcpPolicy(null, authentication -> true))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CenMcpPolicy("syn", null)).isInstanceOf(NullPointerException.class);
    }

    private static McpCaller caller(final String authority) {
        return new McpCaller(McpCallerKind.OIDC, new TestingAuthenticationToken("syn", null, authority), "syn");
    }
}
