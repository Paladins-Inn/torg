/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DCIS uses the Spring Boot 4.2 property names for forwarded headers and the whitelabel error page; the former names
 * are deprecated ({@code server.forward-headers-strategy}) or no longer bound ({@code server.error.whitelabel.enabled}).
 */
class DcisServerConfigurationTest {

    @Test
    void usesTheSpringBoot42PropertyNames() {
        new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    var environment = context.getEnvironment();
                    assertThat(environment.getProperty("server.request.header.forwarded.strategy"))
                            .isEqualTo("framework");
                    assertThat(environment.getProperty("spring.web.error.whitelabel.enabled")).isEqualTo("false");
                    assertThat(environment.containsProperty("server.forward-headers-strategy")).isFalse();
                    assertThat(environment.containsProperty("server.error.whitelabel.enabled")).isFalse();
                });
    }

    @Test
    void runsAtTheRootContext() {
        new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertThat(context.getEnvironment().getProperty("server.servlet.context-path"))
                        .isEqualTo("/"));
    }
}
