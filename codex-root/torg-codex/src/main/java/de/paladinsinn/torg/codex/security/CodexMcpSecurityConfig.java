/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.security.NotLoggedInUserDetails;
import de.paladinsinn.torg.codex.api.observability.UserRequestLoggingFilter;
import de.paladinsinn.torg.codex.api.security.CodexMcpCallers;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries;
import de.paladinsinn.torg.codex.api.security.CodexMcpReaderOwnership;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.core.mcp.api.McpCallerClassifier;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChain;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.DisableEncodeUrlFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.concurrent.Executors;

/**
 * The security of the MCP server of the Torg Codex at {@code /mcp} and {@code /mcp/sso} (ADR-070), built with
 * {@link McpSecurityChainSupport} of torg-mcp. The chain is stateless and has the order {@value #MCP_CHAIN_ORDER}; its
 * paths are disjoint from the other chains.
 *
 * <ul>
 *   <li><b>Credentials.</b> An anonymous caller reads the free tier like the reader REST API. The DriveThruRPG key in
 *       {@code Authorization: ApiKey} gives the ownership of its library and no user profile, so no editorial, profile,
 *       or admin tool (ADR-025, ADR-064). With the profiles of torg-security, a profile API key in {@code X-API-Key}
 *       and a bearer token are accepted as well.</li>
 *   <li><b>Ownership of profile callers.</b> A profile caller owns the publications of the DriveThruRPG key that its
 *       active user profile stores ({@link CodexMcpReaderOwnership}). While the first load of the library runs, it
 *       reads the free tier.</li>
 *   <li><b>Policies.</b> The tools name the rules of the admin chains: the editorial sign-in, the role {@code admin},
 *       and {@code chief-editor} or {@code admin}.</li>
 * </ul>
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "torg.mcp", name = "enabled", havingValue = "true")
public class CodexMcpSecurityConfig {
    /** The order of the MCP chain, before the admin chains. */
    static final int MCP_CHAIN_ORDER = -3;

    /**
     * @return the policy of the editorial tools.
     */
    @Bean
    McpCallerPolicy codexMcpEditorialPolicy() {
        return CodexMcpCallers.editorial();
    }

    /**
     * @return the policy of the admin tools.
     */
    @Bean
    McpCallerPolicy codexMcpAdminPolicy() {
        return CodexMcpCallers.admin();
    }

    /**
     * @return the policy of the tools of chief editors and administrators.
     */
    @Bean
    McpCallerPolicy codexMcpChiefEditorOrAdminPolicy() {
        return CodexMcpCallers.chiefEditorOrAdmin();
    }

    /**
     * @return the kinds of the credentials of the Torg Codex.
     */
    @Bean
    McpCallerClassifier codexMcpCallerClassifier() {
        return CodexMcpCallers.classifier();
    }

    /**
     * @param driveThru   the client of DriveThruRPG.
     * @param coordinator the coordinated cache of the libraries.
     * @param references  the publications of the product ids.
     * @return the libraries of the stored keys of the profile callers.
     */
    @Bean
    CodexMcpLibraries codexMcpLibraries(final DriveThruRPGService driveThru, final LibraryLoadCoordinator coordinator,
                                        final CatalogReferenceQuery references) {
        return new CodexMcpLibraries(driveThru, coordinator, references,
                Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("mcp-library-", 0).factory()),
                Clock.systemUTC());
    }

    /**
     * Builds the stateless chain of both MCP URLs.
     *
     * @param http                  the security builder.
     * @param support               the chain helper of torg-mcp.
     * @param authenticationManager the DriveThruRPG authentication manager.
     * @param libraries             the libraries of the stored keys.
     * @param apiKeys               the profile API keys, with the profiles of torg-security.
     * @param decoders              the decoder of the bearer tokens, with an identity provider.
     * @param converters            the converter of the bearer tokens, with the profiles of torg-security.
     * @param profiles              the query of the user profiles, with the profiles of torg-security.
     * @param callers               the callers of the use cases of the profiles.
     * @param requestLoggers        the boundary log of the user requests.
     * @return the chain.
     */
    @Bean
    @Order(MCP_CHAIN_ORDER)
    @SuppressWarnings("java:S107") // the optional credentials of the chain
    SecurityFilterChain codexMcpSecurityFilterChain(final HttpSecurity http, final McpSecurityChainSupport support,
                                                    final AuthenticationManager authenticationManager,
                                                    final CodexMcpLibraries libraries,
                                                    final ObjectProvider<ApiKeyAuthenticationFilterFactory> apiKeys,
                                                    final ObjectProvider<JwtDecoder> decoders,
                                                    final ObjectProvider<RoleGroupJwtAuthenticationConverter>
                                                            converters,
                                                    final ObjectProvider<UserProfileQuery> profiles,
                                                    final ObjectProvider<SecurityCallerFactory> callers,
                                                    final ObjectProvider<UserRequestLoggingFilter> requestLoggers) {
        McpSecurityChain chain = support.chain(http)
                .credentialFilter(new DriveThruKeyFilter(new ApiKeyAuthenticationFilter(authenticationManager)))
                .customize(h -> h.anonymous(anonymous -> anonymous.principal(NotLoggedInUserDetails.INSTANCE)
                        .authorities("ROLE_" + NotLoggedInUserDetails.FREE_PRODUCT_ID)));
        apiKeys.ifAvailable(chain::apiKeys);
        // The converter exists with the profiles of torg-security; without an identity provider the decoder is null,
        // and the chain accepts no bearer token.
        converters.ifAvailable(converter -> chain.bearer(decoders.getIfAvailable(), converter));
        profiles.ifAvailable(query -> chain.afterAuthentication(
                new CodexMcpReaderOwnership(query, callers.getObject(), libraries)));
        requestLoggers.ifAvailable(logger -> chain.customize(h -> h.addFilterBefore(logger,
                DisableEncodeUrlFilter.class)));
        log.info("Torg Codex MCP security filter chain configured (order={}, stateless, /mcp and /mcp/sso).",
                MCP_CHAIN_ORDER);
        return chain.build();
    }

    /**
     * Authenticates only the DriveThruRPG key in {@code Authorization: ApiKey}. A request without it passes untouched,
     * so a profile API key or a bearer token reaches its own filter and an anonymous caller the anonymous filter.
     */
    static final class DriveThruKeyFilter extends OncePerRequestFilter {
        private final ApiKeyAuthenticationFilter delegate;

        DriveThruKeyFilter(final ApiKeyAuthenticationFilter delegate) {
            this.delegate = delegate;
        }

        @Override
        protected void doFilterInternal(@NonNull final HttpServletRequest request,
                                        @NonNull final HttpServletResponse response,
                                        @NonNull final FilterChain chain) throws ServletException, IOException {
            String header = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (header != null && header.startsWith(ApiKeyAuthenticationFilter.API_KEY_PREFIX)) {
                delegate.doFilter(request, response, chain);
            } else {
                chain.doFilter(request, response);
            }
        }
    }
}
