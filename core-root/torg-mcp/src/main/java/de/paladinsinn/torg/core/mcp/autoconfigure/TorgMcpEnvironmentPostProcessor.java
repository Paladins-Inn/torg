/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.autoconfigure;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Sets the defaults of the MCP server of Spring AI for torg-mcp (ADR-070), with the lowest precedence. With
 * {@code torg.mcp.enabled=true}, the server is stateless and synchronous, so that every tool runs in the thread of its
 * request with the security context of the filter chain. Without it, the server of Spring AI is off, so that a module
 * on the class path never opens an unguarded {@code /mcp}.
 */
public class TorgMcpEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    /** The name of the property source with the defaults. */
    public static final String DEFAULTS = "torgMcpDefaults";
    /** The prefix of the options of the MCP server of Spring AI. */
    static final String SERVER = "spring.ai.mcp.server.";

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {
        boolean enabled = environment.getProperty(TorgMcpProperties.PREFIX + ".enabled", Boolean.class, false);
        Map<String, Object> defaults = enabled
                ? Map.of(SERVER + "protocol", "STATELESS", SERVER + "type", "SYNC")
                : Map.of(SERVER + "enabled", "false");
        environment.getPropertySources().addLast(new MapPropertySource(DEFAULTS, defaults));
    }
}
