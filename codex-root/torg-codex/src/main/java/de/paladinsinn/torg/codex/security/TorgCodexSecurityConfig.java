/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.security.*;
import de.paladinsinn.torg.codex.api.observability.UserRequestLoggingFilter;
import de.paladinsinn.torg.codex.web.notification.NotificationSessionListener;
import de.paladinsinn.torg.core.i18n.consent.CookieConsentController;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.ProfileSessionStateFilter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.DisableEncodeUrlFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.time.Clock;
import java.util.List;

/**
 * Web-application security configuration for Torg Codex.
 *
 * <h2>Design decisions</h2>
 * <ul>
 *   <li>All HTTP endpoints are publicly accessible – content protection happens at the
 *       markup level via {@link de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory}
 *       (which resolves ownership through
 *       {@link de.paladinsinn.torg.codex.api.security.ProductOwnershipResolver})
 *       and {@code <IF:product-id>} blocks in the templates.</li>
 *   <li>Authentication is <em>optional</em>: users may send an
 *       {@code Authorization: ApiKey <key>} header, which triggers DriveThruRPG login.
 *       When present, the owned-product authorities ({@code ROLE_<codexId>}) are added to
 *       the security context so that product-gated content becomes visible.</li>
 *   <li>Sessions are used ({@link SessionCreationPolicy#IF_REQUIRED}) so that a logged-in
 *       user does not have to re-authenticate on every request.</li>
 *   <li>The reader REST API {@code /api/**} has a chain of its own with {@code @Order(0)}. It is
 *       stateless: it ignores browser sessions and needs no CSRF token, because only the
 *       {@code ApiKey} header authenticates there. The browser UI chain therefore applies its CSRF
 *       protection to every request it handles.</li>
 *   <li>Swagger UI ({@code /swagger-ui.html}) and the generated OpenAPI document
 *       ({@code /v3/api-docs}) are explicitly open without authentication (ADR-006, ADR-039).
 *       The OpenAPI document is machine-readable like {@code /api/**}, so the restrictive
 *       browser UI CORS policy does not apply to it.</li>
 *   <li>This chain has {@code @Order(1)} and therefore takes precedence over the
 *       {@code DriveThruSecurityConfig} chain (order 2) that is provided by the
 *       {@code codex-data} library.</li>
 * </ul>
 *
 * <h2>Authority → product-id mapping</h2>
 * At login time {@link DriveThruAuthenticationProvider}
 * resolves the owned DriveThruRPG product IDs to their {@code codexId} strings and places
 * them in {@link DriveThruUserDetails#ownedCodexIds()}.
 * {@code DriveThruUserDetails.getAuthorities()} then emits one
 * {@code ROLE_<codexId>} authority per owned publication.
 * {@link de.paladinsinn.torg.codex.api.security.ProductOwnershipResolver} strips the
 * {@code ROLE_} prefix to obtain the product-id set used for markup gating.
 */
@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication(type =
        org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type.SERVLET)
@org.springframework.context.annotation.Import(CodexAdminSecurityConfig.class)
@EnableMethodSecurity
@EnableConfigurationProperties(WebCorsProperties.class)
@RequiredArgsConstructor
@Slf4j
public class TorgCodexSecurityConfig {

    /** Swagger UI and the generated OpenAPI document, open without authentication (ADR-039). */
    static final String[] SWAGGER_PATHS = {
        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**"
    };

    private static final List<String> UI_CORS_METHODS = List.of("GET", "HEAD", "POST", "OPTIONS");
    private static final List<String> UI_CORS_HEADERS = List.of(
            "Content-Type", "X-CSRF-TOKEN", "HX-Request", "HX-Target", "HX-Current-URL", "Accept");

    private final ObjectProvider<NotificationSessionListener> notificationSessionListener;
    private final ObjectProvider<MeterRegistry> meterRegistry;
    private final ObjectProvider<UserRequestLoggingFilter> userRequestLoggingFilter;

    /** The check of the profile state of web sessions of torg-security (ADR-064); {@code null} if switched off. */
    private ProfileSessionState sessionState;

    /**
     * Setter injection keeps the constructor of the configuration stable.
     *
     * @param sessionStates the check of the profile state of web sessions, if {@code torg.security.session-state} is
     *                      enabled: a profile locked or closed during a session loses its roles and its ownership.
     */
    @Autowired
    void setSessionState(final ObjectProvider<ProfileSessionState> sessionStates) {
        this.sessionState = sessionStates.getIfAvailable();
    }

    /**
     * Shared {@link HttpSessionCsrfTokenRepository} used by both the security filter chain and
     * {@link ApiKeySessionAuthentication} so anti-forgery tokens rotate on login and clear on logout.
     *
     * @return session CSRF token repository
     */
    @Bean
    public HttpSessionCsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    /**
     * Generation-aware {@link org.springframework.security.web.context.SecurityContextRepository}
     * preventing stale request saves from clobbering newer worker batches, newer logins, or logout.
     *
     * @return generation-aware context repository
     */
    @Bean
    public GenerationAwareSecurityContextRepository generationAwareSecurityContextRepository() {
        return new GenerationAwareSecurityContextRepository();
    }

    /**
     * Shares session-local API-key authentication between the login form and header filter.
     *
     * @param authenticationManager the DriveThruRPG authentication manager
     * @param csrfTokenRepository   shared session CSRF token repository
     * @param contextRepository     shared generation-aware context repository
     * @param driveThruRPGService   optional DriveThruRPG service for token-first interactive sign-in
     * @param synchronizer          optional background library synchronizer
     * @param observationRegistry   optional observation registry
     * @return the session authentication service
     */
    @Bean
    public ApiKeySessionAuthentication apiKeySessionAuthentication(
            final AuthenticationManager authenticationManager,
            final HttpSessionCsrfTokenRepository csrfTokenRepository,
            final GenerationAwareSecurityContextRepository contextRepository,
            final ObjectProvider<DriveThruRPGService> driveThruRPGService,
            final ObjectProvider<DriveThruLibrarySynchronizer> synchronizer,
            final ObjectProvider<ObservationRegistry> observationRegistry) {
        ApiKeySessionAuthentication auth = new ApiKeySessionAuthentication(
                authenticationManager, csrfTokenRepository, contextRepository);
        auth.setDriveThruRPGService(driveThruRPGService.getIfAvailable());
        auth.setSynchronizer(synchronizer.getIfAvailable());
        auth.setObservationRegistry(observationRegistry.getIfAvailable(() -> ObservationRegistry.NOOP));
        return auth;
    }

    /**
     * Restrictive CORS source enforced only on browser UI routes (excluding {@code /api/**},
     * {@code /actuator/**} and the OpenAPI document {@code /v3/api-docs/**}).
     *
     * @param corsProperties browser UI CORS configuration properties
     * @return dynamic UI CORS configuration source
     */
    @Bean
    public CorsConfigurationSource uiCorsConfigurationSource(final WebCorsProperties corsProperties) {
        return request -> {
            if (isNonBrowserEndpoint(request)) {
                return null;
            }
            CorsConfiguration config = new CorsConfiguration();
            List<String> allowedOrigins = corsProperties.getAllowedOrigins();
            config.setAllowedOrigins(allowedOrigins);
            config.setAllowedMethods(UI_CORS_METHODS);
            config.setAllowedHeaders(UI_CORS_HEADERS);
            if (!allowedOrigins.isEmpty()) {
                config.setAllowCredentials(true);
            }
            return config;
        };
    }

    /**
     * Builds the stateless {@link SecurityFilterChain} of the reader REST API {@code /api/**} (ADR-023).
     *
     * <p>The chain neither reads nor creates an HTTP session: a browser session cookie has no effect here, and the
     * {@code SecurityContext} lives only for the request. A caller authenticates each request with the
     * {@code Authorization: ApiKey <key>} header, which resolves the full ownership for this request; without it the
     * caller is the anonymous free-tier reader. The editorial API {@code /api/admin/**} has its own chain with a
     * higher priority. The order {@code 0} is shared with the disjoint chain of {@code /discord/**}.</p>
     *
     * @param http                      the security builder
     * @param authenticationManager     the DriveThruRPG authentication manager
     * @param uiCorsConfigurationSource the CORS source, which leaves {@code /api/**} unchanged
     * @return the security filter chain of the reader REST API
     */
    @Bean
    @Order(0)
    // java:S4502: without a session no browser credential reaches this chain. Browsers never send the ApiKey header on
    // their own, so a forged cross-site request runs as the anonymous free-tier reader.
    @SuppressWarnings("java:S4502")
    public SecurityFilterChain torgCodexApiSecurityFilterChain(
            final HttpSecurity http,
            final AuthenticationManager authenticationManager,
            final CorsConfigurationSource uiCorsConfigurationSource) {
        UserRequestLoggingFilter requestLogger = userRequestLoggingFilter.getIfAvailable();
        if (requestLogger != null) {
            http.addFilterBefore(requestLogger, DisableEncodeUrlFilter.class);
        }
        http.securityMatcher("/api", "/api/**")
            .cors(cors -> cors.configurationSource(uiCorsConfigurationSource))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .anonymous(anon -> anon
                .principal(NotLoggedInUserDetails.INSTANCE)
                .authorities("ROLE_" + NotLoggedInUserDetails.FREE_PRODUCT_ID))
            .addFilterBefore(new ApiKeyAuthenticationFilter(authenticationManager),
                UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());

        log.info("Torg Codex REST API security filter chain configured (order=0, stateless, ApiKey header).");
        return http.build();
    }

    /**
     * Builds the primary {@link SecurityFilterChain} for the Torg Codex web application.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain torgCodexSecurityFilterChain(
            final HttpSecurity http,
            final AuthenticationManager authenticationManager,
            final ApiKeySessionAuthentication sessionAuthentication,
            final HttpSessionCsrfTokenRepository csrfTokenRepository,
            final GenerationAwareSecurityContextRepository contextRepository,
            final CorsConfigurationSource uiCorsConfigurationSource,
            final ObjectProvider<DriveThruLibrarySynchronizer> synchronizer,
            final ObjectProvider<LibrarySyncRegistry> syncRegistry,
            final ObjectProvider<LibrarySyncProperties> syncProperties,
            final ObjectProvider<ClientRegistrationRepository> registrations) {

        final LogoutSuccessHandler logoutTarget = CodexLogoutSuccess.handler(registrations.getIfAvailable());
        final ApiKeyAuthenticationFilter apiKeyFilter =
                new ApiKeyAuthenticationFilter(authenticationManager);
        apiKeyFilter.setSessionAuthentication(sessionAuthentication);

        // Distributed library sync (ADR-023): the session takes the run state over in the
        // request thread, right after the security context is available and before header authentication.
        addLibrarySyncMerge(http, synchronizer, syncRegistry, syncProperties, contextRepository);

        // A DriveThruRPG sign-in lasts at most 12 hours in a browser session (ADR-064).
        http.addFilterAfter(new DriveThruSessionLifetimeFilter(Clock.systemUTC()), SecurityContextHolderFilter.class);

        UserRequestLoggingFilter requestLogger = userRequestLoggingFilter.getIfAvailable();
        if (requestLogger != null) {
            http.addFilterBefore(requestLogger, DisableEncodeUrlFilter.class);
        }
        MeterRegistry registry = meterRegistry.getIfAvailable();
        if (registry != null) {
            http.addFilterBefore(new LogoutTimingFilter(registry), LogoutFilter.class);
        }

        exemptCookieChoiceFromCsrfToken(http);
        http
            .cors(cors -> cors.configurationSource(uiCorsConfigurationSource))
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfTokenRepository)
                .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler()))
            .securityContext(sc -> sc.securityContextRepository(contextRepository))
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .anonymous(anon -> anon
                .principal(NotLoggedInUserDetails.INSTANCE)
                .authorities("ROLE_" + NotLoggedInUserDetails.FREE_PRODUCT_ID))
            // Non-admin reader login (/login) is handled explicitly by CodexAuthController using
            // DriveThruRPG API keys rather than UsernamePasswordAuthenticationFilter (FR-014, D7).
            // The OIDC sign-in (ADR-007, ADR-064) starts and returns below /admin (CodexAdminSecurityConfig) and stores
            // its authentication in the same security context; POST /logout ends the whole session and, after an
            // OIDC sign-in, the session at the identity provider (CodexLogoutSuccess).
            .logout(logout -> logout
                .logoutRequestMatcher(request ->
                    "POST".equalsIgnoreCase(request.getMethod())
                        && "/logout".equals(request.getRequestURI()))
                .addLogoutHandler((request, response, authentication) -> {
                    notificationSessionListener.ifAvailable(
                            listener -> listener.cleanupSession(request.getSession(false)));
                    contextRepository.markLoggedOut(request);
                })
                .logoutSuccessHandler((request, response, authentication) -> {
                    log.atInfo()
                        .addKeyValue("event.action", "user-logout")
                        .log("Session signed out");
                    logoutTarget.onLogoutSuccess(request, response, authentication);
                })
                .permitAll())
            .addFilterBefore(apiKeyFilter, UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**").permitAll()
                .requestMatchers(SWAGGER_PATHS).permitAll()
                .anyRequest().permitAll());

        addSessionState(http, sessionState);

        log.info("Torg Codex web security filter chain configured (order=1, UI CSRF/CORS enabled).");
        return http.build();
    }

    /**
     * Exempts the choice of the cookies from the CSRF token, and nothing else (ADR-067).
     *
     * @param http the security builder
     */
    // java:S4502: the request changes only cookies of the visitor and refuses a request of another site; a token would
    // create a session for an anonymous visitor.
    @SuppressWarnings("java:S4502")
    private static void exemptCookieChoiceFromCsrfToken(final HttpSecurity http) {
        http.csrf(csrf -> csrf.ignoringRequestMatchers(
                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CookieConsentController.PATH)));
    }

    /**
     * Adds the check of the profile state of web sessions before the authorization, if it is switched on. A profile
     * locked or closed during a session then loses its roles and its ownership on the next request (ADR-064). The
     * reader chain and the browser chain of the admin surfaces use it.
     *
     * @param http         the security builder
     * @param sessionState the check of the profile state; {@code null} if switched off
     */
    static void addSessionState(final HttpSecurity http, final ProfileSessionState sessionState) {
        if (sessionState != null) {
            http.addFilterBefore(new ProfileSessionStateFilter(sessionState), AuthorizationFilter.class);
        }
    }

    /**
     * Adds the merge of the distributed library sync (ADR-023) right after the security context holder filter, if the
     * library sync is wired. The reader chain and the browser chain of the admin surfaces use it.
     *
     * @param http              the security builder
     * @param synchronizer      the library synchronizer
     * @param syncRegistry      the registry of the runs
     * @param syncProperties    the properties of the library sync
     * @param contextRepository the shared generation-aware context repository
     */
    static void addLibrarySyncMerge(final HttpSecurity http,
                                    final ObjectProvider<DriveThruLibrarySynchronizer> synchronizer,
                                    final ObjectProvider<LibrarySyncRegistry> syncRegistry,
                                    final ObjectProvider<LibrarySyncProperties> syncProperties,
                                    final GenerationAwareSecurityContextRepository contextRepository) {
        DriveThruLibrarySynchronizer librarySynchronizer = synchronizer.getIfAvailable();
        LibrarySyncRegistry runRegistry = syncRegistry.getIfAvailable();
        LibrarySyncProperties properties = syncProperties.getIfAvailable();
        if (librarySynchronizer != null && runRegistry != null && properties != null) {
            http.addFilterAfter(new LibrarySyncMergeFilter(runRegistry, librarySynchronizer, contextRepository,
                    properties, Clock.systemUTC()), SecurityContextHolderFilter.class);
        }
    }

    private static boolean isNonBrowserEndpoint(final HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)
                ? uri.substring(contextPath.length())
                : uri;
        return "/api".equals(path)
                || path.startsWith("/api/")
                || "/mcp".equals(path)
                || path.startsWith("/mcp/")
                || path.startsWith("/.well-known/oauth-protected-resource/")
                || "/actuator".equals(path)
                || path.startsWith("/actuator/")
                || "/v3/api-docs".equals(path)
                || path.startsWith("/v3/api-docs/");
    }
}
