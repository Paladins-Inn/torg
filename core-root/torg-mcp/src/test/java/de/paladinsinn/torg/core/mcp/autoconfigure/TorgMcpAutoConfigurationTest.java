/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

class TorgMcpAutoConfigurationTest {
    @Test
    void theDefaultsDependOnTheSwitch() {
        TorgMcpEnvironmentPostProcessor processor = new TorgMcpEnvironmentPostProcessor();
        MockEnvironment off = new MockEnvironment();
        processor.postProcessEnvironment(off, null);
        MockEnvironment on = new MockEnvironment().withProperty("torg.mcp.enabled", "true");
        processor.postProcessEnvironment(on, null);

        assertThat(off.getProperty("spring.ai.mcp.server.enabled")).isEqualTo("false");
        assertThat(on.getProperty("spring.ai.mcp.server.protocol")).isEqualTo("STATELESS");
        assertThat(on.getProperty("spring.ai.mcp.server.type")).isEqualTo("SYNC");
        assertThat(processor.getOrder()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void theServerMustBeStatelessAndSynchronous() {
        MockEnvironment stateless = new MockEnvironment().withProperty(TorgMcpAutoConfiguration.PROTOCOL, "STATELESS")
                .withProperty(TorgMcpAutoConfiguration.TYPE, "SYNC");

        assertThatCode(() -> TorgMcpAutoConfiguration.requireStatelessSync(stateless)).doesNotThrowAnyException();
        assertThatThrownBy(() -> TorgMcpAutoConfiguration.requireStatelessSync(new MockEnvironment()
                .withProperty(TorgMcpAutoConfiguration.PROTOCOL, "STREAMABLE")
                .withProperty(TorgMcpAutoConfiguration.TYPE, "SYNC"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TorgMcpAutoConfiguration.requireStatelessSync(new MockEnvironment()
                .withProperty(TorgMcpAutoConfiguration.PROTOCOL, "STATELESS")
                .withProperty(TorgMcpAutoConfiguration.TYPE, "ASYNC"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void withoutTheSwitchThereIsNoServer() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgMcpAutoConfiguration.class))
                .run(context -> assertThat(context).doesNotHaveBean(TorgMcpProperties.class));
    }

    @Test
    void theSecondUrlClosesItsServer() {
        McpSsoServer server = new McpSsoServer("/mcp/sso", new JacksonMcpJsonMapper(JsonMapper.builder().build()),
                new McpServerProperties(), List.of(), List.of(), List.of());

        assertThat(server.listTools()).isEmpty();
        assertThat(server.routerFunction()).isNotNull();
        assertThatCode(server::destroy).doesNotThrowAnyException();
    }
}
