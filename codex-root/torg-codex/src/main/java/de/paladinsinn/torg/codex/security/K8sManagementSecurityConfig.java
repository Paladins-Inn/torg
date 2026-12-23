/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Isolates Kubernetes management operations on the NetworkPolicy-protected management port.
 */
@Configuration(proxyBeanMethods = false)
@Profile("k8s")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class K8sManagementSecurityConfig {

    /**
     * Allows the configuration watcher to stop the container without exposing shutdown on the public port.
     *
     * @param http security builder
     * @param managementPort internal management port
     * @return stateless management security chain
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    // java:S4502: the chain is stateless and permits requests only on the internal management port, which the public
    // ingress does not expose. No browser session reaches it.
    @SuppressWarnings("java:S4502")
    public SecurityFilterChain k8sManagementSecurityFilterChain(
            final HttpSecurity http, @Value("${management.server.port}") final int managementPort) {
        return http.securityMatcher("/actuator", "/actuator/**")
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().access((authentication, request) ->
                        new AuthorizationDecision(request.getRequest().getLocalPort() == managementPort)))
                .build();
    }
}
