/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises management-port authorization without stopping a real application context.
 */
@SpringJUnitWebConfig(K8sManagementSecurityConfigTest.TestConfiguration.class)
@ActiveProfiles("k8s")
@TestPropertySource(properties = "management.server.port=8081")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class K8sManagementSecurityConfigTest {

    private static final int MANAGEMENT_PORT = 8081;
    private static final int APPLICATION_PORT = 8080;
    private final WebApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void configureMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void permitsWatcherShutdownOnTheInternalManagementPortWithoutCsrf() throws Exception {
        mvc.perform(post("/actuator/shutdown").with(request -> {
            request.setLocalPort(MANAGEMENT_PORT);
            return request;
        })).andExpect(status().isOk());
    }

    @Test
    void deniesShutdownOnThePublicApplicationPort() throws Exception {
        mvc.perform(post("/actuator/shutdown").with(request -> {
            request.setLocalPort(APPLICATION_PORT);
            return request;
        })).andExpect(status().isForbidden());
    }

    /** Minimal MVC and security context for port-isolation tests. */
    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableWebMvc
    @Import({K8sManagementSecurityConfig.class, ShutdownProbe.class})
    static class TestConfiguration {
    }

    /** Stand-in for the shutdown endpoint which must not close the test context. */
    @RestController
    static class ShutdownProbe {

        @PostMapping("/actuator/shutdown")
        String shutdown() {
            return "shutdown requested";
        }
    }
}
