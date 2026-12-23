/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.Operation;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.UnavailableException;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.web.client.RestClient;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.Stream;

import static jakarta.servlet.http.HttpServletResponse.*;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(OAuth2ResourceServerProperties.class)
@lombok.RequiredArgsConstructor
public class EditorialSecurityConfig {
    /** Session attribute holding the editorial (OIDC) security context; read by the session gauges. */
    public static final String EDITORIAL_CONTEXT_KEY = "EDITORIAL_SECURITY_CONTEXT";
    private static final String START = "/admin/oauth2/authorization/editorial";
    private static final String WWW_AUTHENTICATE = "WWW-Authenticate";
    private static final String EDITORS = "/api/admin/editors";
    private static final String API_MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final int API_CHAIN_ORDER = -2;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private final EditorialProvider provider;

    @Bean
    static EditorialProvider editorialProvider(ObjectProvider<ClientRegistrationRepository> clients, ObjectProvider<JwtDecoder> decoders,
                                   OAuth2ResourceServerProperties resources) {
        return EditorialProvider.configuredProvider(clients, decoders, resources);
    }

    @Bean
    KeycloakEditorialPermissions editorialPermissions(EditorialIdentityPort identities, EditorialPublicationResources mappings,
                                                      RestClient.Builder restClientBuilder) {
        return new KeycloakEditorialPermissions(provider, identities, mappings, keycloakClient(restClientBuilder));
    }

    /** Registers committed publications at the Protection API; without IdP configuration nothing is registered. */
    @Bean
    EditorialPublicationRegistry editorialPublicationRegistry(EditorialPublicationResources mappings,
                                                              RestClient.Builder restClientBuilder) {
        if (!provider.configured()) {
            return EditorialPublicationRegistry.NONE;
        }
        return new KeycloakEditorialPublicationRegistry(provider, mappings, keycloakClient(restClientBuilder));
    }

    /** Keycloak client with short timeouts, built from a clone so the injected builder is never changed. */
    private static RestClient keycloakClient(RestClient.Builder restClientBuilder) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        return restClientBuilder.clone().requestFactory(factory).build();
    }

    @Bean
    EditorialPublicationReconciler editorialPublicationReconciler(EditorialPublicationRegistry registry) {
        return new EditorialPublicationReconciler(registry);
    }

    @Bean
    @Order(API_CHAIN_ORDER)
    // java:S4502: the editorial API is stateless and accepts only bearer tokens in the Authorization header, which a
    // browser never sends on its own. A forged cross-site request therefore carries no credential.
    @SuppressWarnings("java:S4502")
    SecurityFilterChain editorialApi(HttpSecurity http, KeycloakEditorialPermissions permissions) {
        http.securityMatcher("/api/admin", "/api/admin/**")
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable).requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                            res.setHeader(WWW_AUTHENTICATE, "Bearer");
                            problem(res, SC_UNAUTHORIZED, "unauthorized");
                        })
                        .accessDeniedHandler((req, res, ex) -> problem(res, SC_FORBIDDEN, "denied")));
        if (!provider.configured()) {
            return disabled(http, SC_UNAUTHORIZED);
        }
        http.oauth2ResourceServer(o -> o.jwt(j -> j.decoder(provider::decode).jwtAuthenticationConverter(jwt ->
                        new JwtAuthenticationToken(jwt, permissions.roles(jwt.getClaims()))))
                        // Rejected bearer credentials (malformed, expired, wrong audience or token use).
                        .authenticationEntryPoint((req, res, ex) -> {
                            res.setHeader(WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
                            problem(res, SC_UNAUTHORIZED, "invalid-token");
                        }))
                .addFilterBefore(new OncePerRequestFilter() {
                    @Override
                    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                            throws ServletException, IOException {
                        var auth = SecurityContextHolder.getContext().getAuthentication();
                        if (auth instanceof JwtAuthenticationToken jwt) {
                            try {
                                var eligible = permissions.eligible(auth);
                                if (!eligible.chief() && !jwt.getToken().hasClaim("authorization")
                                        && !editorsPath(req)) {
                                    var op = "GET".equals(req.getMethod()) || "HEAD".equals(req.getMethod()) ? Operation.READ : Operation.WRITE;
                                    var ticket = permissions.ticket(eligible, op);
                                    res.setHeader(WWW_AUTHENTICATE, "UMA as_uri=\"" + provider.issuer() + "\", ticket=\"" + ticket + "\"");
                                    problem(res, SC_UNAUTHORIZED, "permission-ticket");
                                    return;
                                }
                            } catch (AccessDeniedException denied) {
                                problem(res, SC_FORBIDDEN, "denied");
                                return;
                            } catch (RuntimeException unavailable) {
                                problem(res, SC_SERVICE_UNAVAILABLE, "unavailable");
                                return;
                            }
                        }
                        try {
                            chain.doFilter(req, res);
                        } catch (ServletException | RuntimeException failure) {
                            if (!unavailable(failure) || res.isCommitted()) {
                                throw failure;
                            }
                            problem(res, SC_SERVICE_UNAVAILABLE, "unavailable");
                        }
                    }
                }, AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().authenticated());
        return http.build();
    }

    @Bean
    @Order(-1)
    SecurityFilterChain editorialBrowser(HttpSecurity http, KeycloakEditorialPermissions permissions,
            @Qualifier("uiCorsConfigurationSource") CorsConfigurationSource uiCors) {
        http.securityMatcher("/admin", "/admin/**");
        if (!provider.configured()) {
            return disabled(http, SC_FORBIDDEN);
        }
        var context = new HttpSessionSecurityContextRepository();
        context.setSpringSecurityContextKey(EDITORIAL_CONTEXT_KEY);
        var cache = new HttpSessionRequestCache();
        cache.setSessionAttrName("EDITORIAL_SAVED_REQUEST");
        cache.setRequestMatcher(req -> "GET".equals(req.getMethod()));
        var csrf = new HttpSessionCsrfTokenRepository();
        csrf.setSessionAttributeName("EDITORIAL_CSRF");
        var clients = new HttpSessionOAuth2AuthorizedClientRepository();
        org.springframework.security.web.authentication.logout.LogoutHandler clearAdmin = (req, res, auth) -> {
            context.saveContext(SecurityContextHolder.createEmptyContext(), req, res);
            cache.removeRequest(req, res);
            csrf.saveToken(null, req, res);
            clients.removeAuthorizedClient("editorial", auth, req, res);
            if (req.getSession(false) != null) {
                req.getSession(false).removeAttribute(
                        HttpSessionOAuth2AuthorizationRequestRepository.class.getName() + ".AUTHORIZATION_REQUEST");
            }
        };
        // Same restrictive cross-origin policy as the reader UI: foreign origins are rejected.
        http.cors(c -> c.configurationSource(uiCors))
                .securityContext(c -> c.securityContextRepository(context))
                .requestCache(c -> c.requestCache(cache))
                .csrf(c -> c.csrfTokenRepository(csrf))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.sendRedirect(req.getContextPath() + START))
                        .accessDeniedHandler((req, res, ex) -> res.setStatus(SC_FORBIDDEN)))
                .oauth2Login(o -> o.clientRegistrationRepository(provider::findByRegistrationId).authorizedClientRepository(clients)
                        .loginPage(START).authorizationEndpoint(a -> a.baseUri("/admin/oauth2/authorization"))
                        .redirectionEndpoint(r -> r.baseUri("/admin/login/oauth2/code/*"))
                        .userInfoEndpoint(u -> u.oidcUserService(req -> browserUser(req, permissions)))
                        .defaultSuccessUrl("/admin")
                        .failureHandler((req, res, ex) -> {
                            clearAdmin.logout(req, res, null);
                            res.setStatus(SC_UNAUTHORIZED);
                        }))
                .logout(l -> l.logoutUrl("/admin/logout").invalidateHttpSession(false).addLogoutHandler(clearAdmin)
                        .logoutSuccessHandler((req, res, auth) -> res.setStatus(SC_NO_CONTENT)))
                .addFilterBefore(new OncePerRequestFilter() {
                    @Override
                    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                            throws ServletException, IOException {
                        var auth = SecurityContextHolder.getContext().getAuthentication();
                        if (auth != null && auth.getPrincipal() instanceof EditorialBrowserUser user) {
                            if (!Instant.now().isBefore(user.deadline)) {
                                clearAdmin.logout(req, res, auth);
                                SecurityContextHolder.clearContext();
                                res.sendRedirect(req.getContextPath() + START);
                                return;
                            }
                            try {
                                permissions.eligible(auth);
                            } catch (AccessDeniedException denied) {
                                clearAdmin.logout(req, res, auth);
                                res.setStatus(SC_FORBIDDEN);
                                return;
                            } catch (RuntimeException unavailable) {
                                res.setStatus(SC_SERVICE_UNAVAILABLE);
                                return;
                            }
                        }
                        try {
                            chain.doFilter(req, res);
                        } catch (ServletException | RuntimeException failure) {
                            if (!unavailable(failure) || res.isCommitted()) {
                                throw failure;
                            }
                            res.setStatus(SC_SERVICE_UNAVAILABLE);
                        }
                    }
                }, AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().access((auth, req) ->
                        new org.springframework.security.authorization.AuthorizationDecision(
                                auth.get().getPrincipal() instanceof EditorialBrowserUser)));
        return http.build();
    }

    private EditorialBrowserUser browserUser(OidcUserRequest req, KeycloakEditorialPermissions permissions) {
        var id = req.getIdToken();
        var access = req.getAccessToken();
        try {
            var jwt = provider.decode(access.getTokenValue());
            if (!id.getSubject().equals(jwt.getSubject())) {
                throw new OAuth2AuthenticationException("invalid_token");
            }
            var deadline = Stream.of(id.getExpiresAt(), access.getExpiresAt(), jwt.getExpiresAt())
                    .min(Comparator.naturalOrder()).orElseThrow();
            if (!deadline.isAfter(Instant.now())) {
                throw new OAuth2AuthenticationException("invalid_token");
            }
            var roles = new ArrayList<>(permissions.roles(id.getClaims()));
            if (roles.isEmpty()) {
                throw new OAuth2AuthenticationException("insufficient_scope");
            }
            return new EditorialBrowserUser(roles, id, access.getTokenValue(), deadline);
        } catch (JwtException | NullPointerException ex) {
            throw new OAuth2AuthenticationException("invalid_token");
        }
    }

    /** Display names need no publication scope, so plain admin access tokens skip the UMA challenge there. */
    private static boolean editorsPath(HttpServletRequest req) {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        return EDITORS.equals(path) || path.startsWith(EDITORS + "/");
    }

    /** Whether a failure escaping the admin surfaces was caused by an unavailable authorization service. */
    private static boolean unavailable(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof UnavailableException) {
                return true;
            }
        }
        return false;
    }

    /**
     * Writes a machine-readable outcome of the admin API without protected details or redirects. Codes distinguish
     * missing ({@code unauthorized}) and rejected ({@code invalid-token}) credentials, the target-independent UMA
     * challenge ({@code permission-ticket}), operation denial ({@code denied}) and an unavailable authorization
     * service ({@code unavailable}).
     */
    private static void problem(HttpServletResponse res, int status, String code) throws IOException {
        res.setStatus(status);
        res.setHeader("Cache-Control", "private, no-store");
        res.setContentType(API_MEDIA_TYPE);
        res.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"Editorial access was not granted.\"}");
    }

    private static SecurityFilterChain disabled(HttpSecurity http, int status) {
        return http.requestCache(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.setStatus(status))
                        .accessDeniedHandler((req, res, ex) -> res.setStatus(status)))
                .authorizeHttpRequests(a -> a.anyRequest().denyAll()).build();
    }
}
