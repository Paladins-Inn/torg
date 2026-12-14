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
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

/**
 * Security of the DCIS (ADR-007, ADR-043): the REST API under {@code /api/**} is a stateless OAuth2 resource server
 * validating bearer JWTs, the UI uses the OIDC login with CSRF protection. Reading operatives is public, every
 * write needs a login. Without an identity provider the DCIS fails closed: everything that is not public is denied.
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

    /** Read access of the REST API that does not need a token. */
    static final String[] PUBLIC_API_READS = {
        "/api/factions", "/api/factions/*/operatives", "/api/factions/*/operatives/*", "/api/cosms"
    };

    /** Static resources of the UI and the images (portraits are public, ADR-042). */
    static final String[] PUBLIC_RESOURCES = {"/images/**", "/webjars/**", "/themes/**", "/js/**", "/error"};

    /** Root, faction list and read-only detail pages of the UI: the tenant is the first path segment. */
    static final String[] PUBLIC_PAGES = {
        "/", "/{faction:[a-z0-9-]+}", "/{faction:[a-z0-9-]+}/", "/{faction:[a-z0-9-]+}/{id:[0-9a-fA-F-]{36}}"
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
     * @param groupClaim the claim containing the Keycloak groups.
     * @return the converter translating bearer tokens into authentications.
     */
    @Bean
    public KeycloakGroupJwtAuthenticationConverter keycloakGroupJwtAuthenticationConverter(
            @Value("${dcis.security.group-claim:" + KeycloakGroupAuthoritiesMapper.DEFAULT_GROUP_CLAIM + "}")
            final String groupClaim) {
        return new KeycloakGroupJwtAuthenticationConverter(groupClaim);
    }

    /**
     * @return the factory translating the authentication into the use-case caller.
     */
    @Bean
    public OperativeCallerFactory operativeCallerFactory() {
        return new OperativeCallerFactory();
    }

    /**
     * The REST API: stateless, no CSRF (bearer tokens are not sent by browsers on their own).
     *
     * @param http      the security builder.
     * @param decoders  the JWT decoder, if an issuer is configured.
     * @param converter the converter of validated tokens.
     * @return the security filter chain of the REST API.
     * @throws Exception if the chain can not be built.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain dcisApiSecurityFilterChain(
            final HttpSecurity http,
            final ObjectProvider<JwtDecoder> decoders,
            final KeycloakGroupJwtAuthenticationConverter converter
    ) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, PUBLIC_API_READS).permitAll()
                        .anyRequest().authenticated());

        if (decoders.getIfAvailable() != null) {
            log.info("Bearer token validation enabled for the REST API.");
            http.oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)));
        } else {
            log.warn("No JWT issuer configured; the REST API denies all non-public requests.");
            http.exceptionHandling(exceptions ->
                    exceptions.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        }

        return http.build();
    }

    /**
     * The UI: OIDC login, CSRF protection, public read-only pages.
     *
     * @param http          the security builder.
     * @param registrations the OIDC client registrations, if configured.
     * @param mapper        the group to role mapper.
     * @return the security filter chain of the UI.
     * @throws Exception if the chain can not be built.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain dcisSecurityFilterChain(
            final HttpSecurity http,
            final ObjectProvider<ClientRegistrationRepository> registrations,
            final KeycloakGroupAuthoritiesMapper mapper
    ) throws Exception {
        http.csrf(csrf -> csrf
                        .csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                        .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler()))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_RESOURCES).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                        .anyRequest().authenticated());

        if (registrations.getIfAvailable() != null) {
            log.info("OIDC login enabled.");
            http.oauth2Login(login -> login.userInfoEndpoint(userInfo -> userInfo.userAuthoritiesMapper(mapper)))
                    .logout(logout -> logout.logoutSuccessUrl("/"));
        } else {
            log.warn("No OIDC client registration configured; DCIS denies all non-public requests.");
            http.exceptionHandling(exceptions ->
                    exceptions.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        }

        return http.build();
    }
}
