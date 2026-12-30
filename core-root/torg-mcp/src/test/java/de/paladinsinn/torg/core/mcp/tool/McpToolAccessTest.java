/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class McpToolAccessTest {
    static final McpCaller ANONYMOUS = new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:a");
    static final McpCaller READER = new McpCaller(McpCallerKind.DRIVETHRU_KEY,
            new TestingAuthenticationToken("reader", null, "ROLE_READER"), "drivethru:r");
    static final McpCaller ADMIN = new McpCaller(McpCallerKind.OIDC, new TestingAuthenticationToken("admin", null,
            List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new UserProfileAuthority(UUID.randomUUID()))),
            "profile:admin");

    static McpAccessRule rule(final McpAudience audience, final List<String> roles, final List<String> policies,
                              final boolean write, final String group) {
        return new McpAccessRule("tool", audience, roles, policies, write, "", group, false);
    }

    private static McpCallerPolicy policy(final String name, final boolean permits) {
        return new McpCallerPolicy() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public boolean permits(final McpCaller caller) {
                return permits;
            }
        };
    }

    @Test
    void theAudiencesRolesPoliciesAndWrites() {
        TorgMcpProperties properties = new TorgMcpProperties();
        McpToolAccess access = new McpToolAccess(properties, List.of(policy("yes", true), policy("no", false)));

        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), false, ""), ANONYMOUS)).isEmpty();
        assertThat(access.refusal(rule(McpAudience.AUTHENTICATED, List.of(), List.of(), false, ""), ANONYMOUS))
                .contains(McpErrorCode.DENIED);
        assertThat(access.refusal(rule(McpAudience.AUTHENTICATED, List.of(), List.of(), false, ""), READER))
                .isEmpty();
        assertThat(access.refusal(rule(McpAudience.PROFILE, List.of(), List.of(), false, ""), READER))
                .contains(McpErrorCode.DENIED);
        assertThat(access.refusal(rule(McpAudience.PROFILE, List.of(), List.of(), false, ""), ADMIN)).isEmpty();
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), true, ""), READER))
                .contains(McpErrorCode.DENIED);
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), true, ""), ADMIN)).isEmpty();
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of("ADMIN"), List.of(), false, ""), READER))
                .contains(McpErrorCode.DENIED);
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of("ADMIN"), List.of(), false, ""), ADMIN))
                .isEmpty();
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of("yes"), false, ""), ADMIN)).isEmpty();
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of("yes", "no"), false, ""), ADMIN))
                .contains(McpErrorCode.DENIED);
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of("unknown"), false, ""), ADMIN))
                .contains(McpErrorCode.DENIED);
        assertThat(access.knowsPolicy("yes")).isTrue();
        assertThat(access.knowsPolicy("unknown")).isFalse();
    }

    @Test
    void theSwitchesMakeToolsUnavailable() {
        TorgMcpProperties properties = new TorgMcpProperties();
        TorgMcpProperties.ToolGroup off = new TorgMcpProperties.ToolGroup();
        off.setEnabled(false);
        properties.setTools(Map.of("off", off, "on", new TorgMcpProperties.ToolGroup()));
        McpToolAccess access = new McpToolAccess(properties, List.of());

        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), false, "off"), ADMIN))
                .contains(McpErrorCode.UNAVAILABLE);
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), false, "on"), ADMIN)).isEmpty();
        properties.getWrites().setEnabled(false);
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), true, ""), ADMIN))
                .contains(McpErrorCode.UNAVAILABLE);
        assertThat(access.refusal(rule(McpAudience.PUBLIC, List.of(), List.of(), false, ""), ADMIN)).isEmpty();
    }

    @Test
    void theListFilterHidesWhatTheGuardRefuses() {
        McpAccessRegistry rules = new McpAccessRegistry();
        rules.register(new McpAccessRule("secret", McpAudience.PUBLIC, List.of("ADMIN"), List.of(), false, "", "",
                false));
        McpToolListFilter filter = new McpToolListFilter(rules, new McpToolAccess(new TorgMcpProperties(), List.of()));
        McpSchema.Tool secret = McpSchema.Tool.builder().name("secret").inputSchema(new McpSchema.JsonSchema("object",
                Map.of(), List.of(), null, null, null)).build();
        McpSchema.Tool unknown = McpSchema.Tool.builder().name("unknown").inputSchema(new McpSchema.JsonSchema(
                "object", Map.of(), List.of(), null, null, null)).build();

        assertThat(filter.isVisible(McpTransportContext.EMPTY, secret)).isFalse();
        assertThat(filter.isVisible(McpTransportContext.create(Map.of(McpCaller.CONTEXT_KEY, ADMIN)), secret))
                .isTrue();
        assertThat(filter.isVisible(McpTransportContext.create(Map.of(McpCaller.CONTEXT_KEY, ADMIN)), unknown))
                .isFalse();
    }

    @Test
    void theRegistryRefusesTwoDifferentRulesOfOneTool() {
        McpAccessRegistry rules = new McpAccessRegistry();
        McpAccessRule rule = rule(McpAudience.PUBLIC, List.of(), List.of(), false, "");
        rules.register(rule);
        rules.register(rule);

        assertThat(rules.find("tool")).isEqualTo(Optional.of(rule));
        assertThatThrownBy(() -> rules.register(rule(McpAudience.PROFILE, List.of(), List.of(), false, "")))
                .isInstanceOf(IllegalStateException.class);
    }
}
