/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.security.AdminRole;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;
import java.util.Objects;

/**
 * The wiring of the MCP server of Core Earth News (ADR-065, ADR-070), with {@code torg.mcp.enabled=true}. The filter
 * chain of {@code /mcp} and {@code /mcp/sso} comes before the chain of the web UI. It accepts the API keys of the user
 * profiles in the header {@code X-API-Key} (ADR-064), which are valid nowhere else in CEN, and the bearer tokens with
 * the converter of torg-security. Without an identity provider for the bearer tokens, {@code /mcp/sso} answers 401 to
 * every caller. With an identity provider, a token MUST name the client as audience (constitution V), so CEN does not
 * start with the profile {@value #SSO_PROFILE} without {@value #AUDIENCES}, like the REST API of the DCIS.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "torg.mcp", name = "enabled", havingValue = "true")
public class CenMcpConfiguration {
    /** The audiences of the bearer tokens; the Helm chart sets the client id. */
    static final String AUDIENCES = "spring.security.oauth2.resourceserver.jwt.audiences";
    /** The profile of the single sign-on in the cluster (ADR-027, ADR-064). */
    static final String SSO_PROFILE = "sso";

    /**
     * @param http        the security builder.
     * @param support     the chain builder of torg-mcp.
     * @param decoders    the JWT decoder, if an issuer is configured.
     * @param converter   the converter of validated tokens of torg-security; it resolves the shared user profile.
     * @param apiKeys     the filter of the API keys of the user profiles of torg-security.
     * @param environment the environment, for the check of the audience with the profile {@value #SSO_PROFILE}.
     * @return the security filter chain of the MCP server.
     */
    @Bean
    @Order(0)
    public SecurityFilterChain cenMcpSecurityFilterChain(final HttpSecurity http, final McpSecurityChainSupport support,
                                                         final ObjectProvider<JwtDecoder> decoders,
                                                         final RoleGroupJwtAuthenticationConverter converter,
                                                         final ApiKeyAuthenticationFilterFactory apiKeys,
                                                         final Environment environment) {
        JwtDecoder decoder = decoders.getIfAvailable();
        if (decoder == null) {
            log.warn("No JWT issuer configured; the MCP URL for bearer tokens refuses every caller.");
        } else if (environment.matchesProfiles(SSO_PROFILE)) {
            requireAudience(environment);
        }
        return support.chain(http).apiKeys(apiKeys).bearer(decoder, converter).build();
    }

    /**
     * @param callers the factory of the editors.
     * @return the policy of the editor tools: the rule of the editor area.
     */
    @Bean
    public McpCallerPolicy cenMcpEditorPolicy(final EditorCallerFactory callers) {
        return new CenMcpPolicy(CenMcpPolicy.EDITOR, authentication -> callers.from(authentication).isEditor());
    }

    /**
     * @return the policy of the admin tools: the rule of the admin pages.
     */
    @Bean
    public McpCallerPolicy cenMcpAdminPolicy() {
        return new CenMcpPolicy(CenMcpPolicy.ADMIN, AdminRole::isHeldBy);
    }

    /**
     * @return the mapping of the exceptions of the CEN use cases to the results of the tools.
     */
    @Bean
    public McpExceptionClassifier cenMcpExceptionClassifier() {
        return new CenMcpExceptionClassifier();
    }

    /**
     * Fail fast: a bearer token must name the client as audience (constitution V). The binder reads the list in every
     * form: a YAML list ({@code audiences[0]}, as the Helm chart writes it) and a comma-separated value.
     *
     * @param environment the environment.
     * @throws IllegalStateException without an audience.
     */
    static void requireAudience(final Environment environment) {
        List<String> audiences = Binder.get(environment).bind(AUDIENCES, Bindable.listOf(String.class))
                .orElse(List.of());
        if (audiences.stream().allMatch(audience -> Objects.toString(audience, "").isBlank())) {
            throw new IllegalStateException("Bearer tokens at the MCP server need " + AUDIENCES + " (the client id).");
        }
    }
}
