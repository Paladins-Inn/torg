/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.ProfileUnavailableFilter;
import jakarta.servlet.Filter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.SecurityContextHolderFilter;

/**
 * Builds the security filter chain of the MCP server of an application (ADR-070). The chain matches both URLs and the
 * protected resource metadata; it is stateless, without CSRF protection, request cache, and logout. In this order it
 * refuses a foreign {@code Origin} (403) and more than one credential (400), authenticates the credential filters of the
 * application, the profile API keys, and the bearer tokens, runs the filters of the application after the
 * authentication, and counts the request against the rate limit (429). The URL for anonymous callers and API keys
 * permits every caller and never asks for a credential; the URL for callers with a bearer token accepts only them and
 * answers 401 with {@code WWW-Authenticate} and {@code resource_metadata} (RFC 9728).
 */
public final class McpSecurityChain {
    private final HttpSecurity http;
    private final McpSecurityChainSupport support;
    private final List<Filter> credentialFilters = new ArrayList<>();
    private final List<Filter> afterAuthentication = new ArrayList<>();
    private final List<Customizer<HttpSecurity>> customizers = new ArrayList<>();
    private ApiKeyAuthenticationFilterFactory apiKeys;
    private JwtDecoder decoder;
    private Converter<Jwt, ? extends AbstractAuthenticationToken> converter;

    McpSecurityChain(final HttpSecurity http, final McpSecurityChainSupport support) {
        this.http = http;
        this.support = support;
    }

    /**
     * Accepts the profile API keys of torg-security in the header {@code X-API-Key} (ADR-064).
     *
     * @param factory the factory of the filter of the API keys.
     * @return this builder.
     */
    public McpSecurityChain apiKeys(final ApiKeyAuthenticationFilterFactory factory) {
        this.apiKeys = factory;
        return this;
    }

    /**
     * Accepts bearer tokens. Without a decoder, the chain accepts none, and the URL for callers with a bearer token
     * answers 401 to everyone.
     *
     * @param jwtDecoder the decoder of the tokens with the checks of the audience and of {@code typ}; {@code null}
     *                   without an identity provider.
     * @param jwtConverter the converter of a valid token into the authentication, for example the one of torg-security.
     * @return this builder.
     */
    public McpSecurityChain bearer(final JwtDecoder jwtDecoder,
                                   final Converter<Jwt, ? extends AbstractAuthenticationToken> jwtConverter) {
        this.decoder = jwtDecoder;
        this.converter = jwtConverter;
        return this;
    }

    /**
     * Adds a filter of the application that authenticates a credential of its own, for example the DriveThruRPG key of
     * the Torg Codex. It runs before the bearer tokens, in the order of the calls.
     *
     * @param filter the filter.
     * @return this builder.
     */
    public McpSecurityChain credentialFilter(final Filter filter) {
        credentialFilters.add(filter);
        return this;
    }

    /**
     * Adds a filter of the application that runs after the authentication and before the rate limit, for example the
     * ownership of the profile callers of the Torg Codex.
     *
     * @param filter the filter.
     * @return this builder.
     */
    public McpSecurityChain afterAuthentication(final Filter filter) {
        afterAuthentication.add(filter);
        return this;
    }

    /**
     * Adds a change of the chain that the builder does not cover, for example the principal of anonymous callers.
     *
     * @param customizer the change, applied before the chain is built.
     * @return this builder.
     */
    public McpSecurityChain customize(final Customizer<HttpSecurity> customizer) {
        customizers.add(customizer);
        return this;
    }

    /**
     * @return the security filter chain of the MCP server.
     */
    // java:S4502: the chain is stateless and accepts only credentials in headers that a browser never sends on its own;
    // the filter of the header Origin refuses requests of web pages.
    @SuppressWarnings("java:S4502")
    public SecurityFilterChain build() {
        String mcp = support.getMcpEndpoint();
        String sso = support.getSsoEndpoint();
        String metadata = McpSecurityChainSupport.METADATA_PATH;
        http.securityMatcher(mcp, mcp + "/**", sso, sso + "/**", metadata + mcp, metadata + mcp + "/**",
                        metadata + sso)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .addFilterBefore(new McpOriginFilter(support.getAllowedOrigins()), SecurityContextHolderFilter.class)
                .addFilterBefore(new McpCredentialExclusivityFilter(), SecurityContextHolderFilter.class);
        credentialFilters.forEach(filter -> http.addFilterBefore(filter, BearerTokenAuthenticationFilter.class));
        if (apiKeys != null) {
            http.addFilterBefore(apiKeys.create(), BearerTokenAuthenticationFilter.class);
        }
        AuthenticationEntryPoint entryPoint;
        if (decoder != null) {
            BearerTokenAuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
            bearerEntryPoint.setResourceMetadataParameterResolver(support::resourceMetadataUrl);
            entryPoint = bearerEntryPoint;
            http.addFilterBefore(new ProfileUnavailableFilter(), BearerTokenAuthenticationFilter.class)
                    .oauth2ResourceServer(server -> server.authenticationEntryPoint(bearerEntryPoint)
                            .protectedResourceMetadata(metadataConfigurer -> metadataConfigurer
                                    .protectedResourceMetadataCustomizer(support::customizeMetadata))
                            .jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(converter)));
        } else {
            entryPoint = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        }
        afterAuthentication.forEach(filter -> http.addFilterAfter(filter, AnonymousAuthenticationFilter.class));
        http.addFilterAfter(new McpRateLimitFilter(support.getCallers(), support.getLimiter(), support.getMetrics()),
                        AnonymousAuthenticationFilter.class)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(entryPoint))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(sso, sso + "/").access(bearerOnly())
                        .requestMatchers(mcp, mcp + "/").permitAll()
                        .requestMatchers(metadata + "/**").permitAll()
                        .anyRequest().denyAll());
        customizers.forEach(customizer -> customizer.customize(http));
        return http.build();
    }

    /**
     * @return the rule of the URL for callers with a bearer token: an anonymous caller gets 401, any other credential 403.
     */
    static AuthorizationManager<RequestAuthorizationContext> bearerOnly() {
        return (authentication, context) ->
                new AuthorizationDecision(authentication.get() instanceof AbstractOAuth2TokenAuthenticationToken<?>);
    }
}
