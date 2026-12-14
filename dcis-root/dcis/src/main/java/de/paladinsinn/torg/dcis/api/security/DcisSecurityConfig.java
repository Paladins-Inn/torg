/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Security of the DCIS: Keycloak OIDC login with group based roles (RBAC, ADR-007).
 *
 * <p>Health, info and Prometheus endpoints are public; everything else requires a login. Without a configured
 * OIDC client registration (profile {@code sso}) the system fails closed and answers 401.</p>
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableMethodSecurity(jsr250Enabled = true)
public class DcisSecurityConfig {
    /** Actuator endpoints, Swagger UI and the OpenAPI document that are accessible without login (ADR-039). */
    static final String[] PUBLIC_PATHS = {
        "/actuator/health", "/actuator/health/**", "/actuator/info", "/actuator/prometheus",
        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**"
    };

    /**
     * @param groupClaim the claim containing the Keycloak groups.
     * @return the mapper translating Keycloak groups into roles.
     */
    @Bean
    public KeycloakGroupAuthoritiesMapper keycloakGroupAuthoritiesMapper(
            @Value("${dcis.security.group-claim:" + KeycloakGroupAuthoritiesMapper.DEFAULT_GROUP_CLAIM + "}")
            final String groupClaim) {
        return new KeycloakGroupAuthoritiesMapper(groupClaim);
    }

    /**
     * @return the factory translating the authentication into the use-case caller.
     */
    @Bean
    public OperativeCallerFactory operativeCallerFactory() {
        return new OperativeCallerFactory();
    }

    /**
     * @param http          the security builder.
     * @param registrations the OIDC client registrations, if configured.
     * @param mapper        the group to role mapper.
     * @return the security filter chain of the DCIS.
     * @throws Exception if the chain can not be built.
     */
    @Bean
    public SecurityFilterChain dcisSecurityFilterChain(
            final HttpSecurity http,
            final ObjectProvider<ClientRegistrationRepository> registrations,
            final KeycloakGroupAuthoritiesMapper mapper
    ) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers(PUBLIC_PATHS).permitAll()
                .anyRequest().authenticated());

        if (registrations.getIfAvailable() != null) {
            log.info("OIDC login enabled.");
            http.oauth2Login(login -> login.userInfoEndpoint(userInfo -> userInfo.userAuthoritiesMapper(mapper)))
                    .logout(Customizer.withDefaults());
        } else {
            log.warn("No OIDC client registration configured; DCIS denies all non-public requests.");
            http.exceptionHandling(exceptions ->
                    exceptions.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        }

        return http.build();
    }
}
