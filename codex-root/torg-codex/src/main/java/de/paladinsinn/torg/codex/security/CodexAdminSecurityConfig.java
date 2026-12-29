/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruLibrarySynchronizer;
import de.paladinsinn.security.GenerationAwareSecurityContextRepository;
import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.torg.codex.api.security.CodexLoginReturnTo;
import de.paladinsinn.torg.codex.api.security.CodexOidcAuthoritiesMapper;
import de.paladinsinn.torg.codex.api.security.CodexSignIns;
import de.paladinsinn.torg.codex.api.security.ProfileEditorialPermissions;
import de.paladinsinn.torg.codex.api.security.ProfileCatalogRepeatPermission;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.LandingPageSuccessHandler;
import de.paladinsinn.torg.core.security.security.LoginReturnToFilter;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.ProfileUnavailableFilter;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.lang.NonNull;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.function.Predicate;

import static jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN;
import static jakarta.servlet.http.HttpServletResponse.SC_SERVICE_UNAVAILABLE;
import static jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED;

/**
 * The security of the admin surfaces {@code /admin/**} and {@code /api/admin/**} of the Torg Codex (ADR-025, ADR-064).
 *
 * <ul>
 *   <li><b>One session, one security context.</b> The browser chain of {@code /admin/**} uses the security context
 *       repository, the CSRF token repository, the request cache, and the authorized clients of the reader chain. An
 *       OpenID Connect (OIDC) sign-in starts at {@value #START} and returns to {@code /admin/login/oauth2/code/sso}; it
 *       replaces a DriveThruRPG sign-in of the session. {@code POST /logout} of the reader chain ends the whole
 *       session.</li>
 *   <li><b>Return to the page.</b> The sign-in link of a page names the page in the parameter {@code returnTo}
 *       ({@link CodexLoginReturnTo}); after the sign-in, the browser returns to it. The explicit page wins over a saved
 *       protected page. Without either, every user lands on the start page {@code /}.</li>
 *   <li><b>Profiles.</b> The login mapper of torg-security creates or synchronizes the user profile
 *       ({@link CodexOidcAuthoritiesMapper}). A DriveThruRPG key stored in the profile is handled like the sign-in
 *       with the key ({@link CodexOidcSignIn}): the sign-in completes at once, and the library loads in the background
 *       with progress toasts. The library sync merge runs in this chain too, because the reader ownership counts on
 *       the admin surfaces for reading, for example in previews of locked content.</li>
 *   <li><b>Access.</b> {@code /admin/**} requires an OIDC sign-in with an active profile and an editorial role, the
 *       system information the role {@code admin}; the home {@code /admin} also opens for {@code admin} and leads an admin
 *       to the list of the profiles. {@code /api/admin/**} is stateless and requires a bearer token or a
 *       profile API key ({@code X-API-Key}); the profile REST API needs only the credential, because its use cases
 *       decide the access. A DriveThruRPG sign-in never reaches the admin surfaces.</li>
 *   <li><b>Without the profile {@code sso}</b> ({@code torg.security.enabled} off) both surfaces stay closed.</li>
 * </ul>
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CodexAdminSecurityConfig {
    /** The start of the OIDC sign-in. */
    public static final String START = "/admin/oauth2/authorization/sso";
    static final String AUTHORIZATION_BASE = "/admin/oauth2/authorization";
    static final String CALLBACK = "/admin/login/oauth2/code/*";
    static final String SYSTEM_INFORMATION = "/admin/system-information";
    static final String CATALOG_EVENTS = "/admin/catalog-events";
    static final String API_SYSTEM_INFORMATION = "/api/admin/system-information";
    static final String EDITORIAL_HOME = "/admin";
    /** The start page of the Torg Codex, the landing page of a sign-in without a page of origin. */
    static final String HOME = "/";
    static final String API_MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    static final String AUDIENCES = "spring.security.oauth2.resourceserver.jwt.audiences";
    static final String PROFILE_API_PATH = "torg.security.api.base-path";
    static final String DEFAULT_PROFILE_API_PATH = "/api/admin/user-profile";
    private static final String WWW_AUTHENTICATE = "WWW-Authenticate";
    private static final int API_CHAIN_ORDER = -2;
    private static final int BROWSER_CHAIN_ORDER = -1;

    /**
     * @return the editorial grants of the caller from the roles of its user profile.
     */
    @Bean
    ProfileEditorialPermissions editorialPermissions() {
        return new ProfileEditorialPermissions();
    }

    /** The admin surfaces with the profile {@code sso}: OIDC, bearer tokens, and profile API keys. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "torg.security", name = "enabled", havingValue = "true")
    static class Sso {
        /** The check of the profile state of web sessions of torg-security (ADR-064); {@code null} if switched off. */
        private ProfileSessionState sessionState;

        /**
         * Setter injection keeps the signature of the chain methods stable.
         *
         * @param sessionStates the check of the profile state of web sessions, if
         *                      {@code torg.security.session-state} is enabled: a profile locked or closed during a
         *                      session loses its roles and its ownership.
         */
        @Autowired
        void setSessionState(final ObjectProvider<ProfileSessionState> sessionStates) {
            this.sessionState = sessionStates.getIfAvailable();
        }

        @Bean
        @Order(API_CHAIN_ORDER)
        // java:S4502: the admin API is stateless and accepts only a bearer token or an API key in a header, which a
        // browser never sends on its own. A forged cross-site request therefore carries no credential.
        @SuppressWarnings("java:S4502")
        SecurityFilterChain adminApi(final HttpSecurity http, final ApiKeyAuthenticationFilterFactory apiKeys,
                                     final RoleGroupJwtAuthenticationConverter bearer,
                                     final Environment environment) {
            requireAudience(environment);
            String profiles = environment.getProperty(PROFILE_API_PATH, DEFAULT_PROFILE_API_PATH);
            http.securityMatcher("/api/admin", "/api/admin/**")
                    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .csrf(AbstractHttpConfigurer::disable).requestCache(AbstractHttpConfigurer::disable)
                    .logout(AbstractHttpConfigurer::disable)
                    .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                                res.setHeader(WWW_AUTHENTICATE, "Bearer");
                                problem(res, SC_UNAUTHORIZED, "unauthorized");
                            })
                            .accessDeniedHandler((req, res, ex) -> problem(res, SC_FORBIDDEN, "denied")))
                    .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(bearer))
                            // Rejected bearer credentials (malformed, expired, wrong issuer, audience, or type).
                            .authenticationEntryPoint((req, res, ex) -> {
                                res.setHeader(WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
                                problem(res, SC_UNAUTHORIZED, "invalid-token");
                            }))
                    // Profile API keys are valid only here (ADR-064); the reader API keeps Authorization: ApiKey.
                    .addFilterBefore(apiKeys.create(), BearerTokenAuthenticationFilter.class)
                    // A valid token whose user profile is not available: a temporary failure, no refusal (ADR-064).
                    .addFilterBefore(new ProfileUnavailableFilter((req, res, ex) ->
                            problem(res, SC_SERVICE_UNAVAILABLE, "unavailable")), BearerTokenAuthenticationFilter.class)
                    .addFilterBefore(new UnavailableFilter(true), AuthorizationFilter.class)
                    .authorizeHttpRequests(a -> a
                            .requestMatchers(API_SYSTEM_INFORMATION, API_SYSTEM_INFORMATION + "/**")
                            .access(allow(CodexSignIns::admin))
                            .requestMatchers(profiles, profiles + "/**")
                            .access(allow(auth -> CodexSignIns.profileId(auth).isPresent()))
                            .anyRequest().access(allow(CodexSignIns::editorial)));
            log.info("Torg Codex admin API security filter chain configured (order=-2, bearer token, X-API-Key).");
            return http.build();
        }

        @Bean
        @Order(BROWSER_CHAIN_ORDER)
        @SuppressWarnings("java:S107") // the chain shares the repositories of the reader chain
        SecurityFilterChain adminBrowser(final HttpSecurity http,
                                         final GenerationAwareSecurityContextRepository contextRepository,
                                         final HttpSessionCsrfTokenRepository csrfTokenRepository,
                                         @Qualifier("uiCorsConfigurationSource") final CorsConfigurationSource uiCors,
                                         final UserProfileLoginAuthoritiesMapper profileLogin,
                                         final UserProfileQuery profiles, final SecurityCallerFactory callers,
                                         final ApiKeySessionAuthentication sessionAuthentication,
                                         final ObjectProvider<WebNotificationSupport> notifications,
                                         final ObjectProvider<DriveThruLibrarySynchronizer> synchronizer,
                                         final ObjectProvider<LibrarySyncRegistry> syncRegistry,
                                         final ObjectProvider<LibrarySyncProperties> syncProperties,
                                         final ObjectProvider<ClientRegistrationRepository> clients,
                                         final Environment environment) {
            if (clients.getIfAvailable() == null) {
                throw new IllegalStateException("torg.security.enabled needs the OIDC client registration sso "
                        + "(profile sso).");
            }
            // The default attribute of the request cache, shared with the reader chain; only pages are saved.
            HttpSessionRequestCache cache = new HttpSessionRequestCache();
            cache.setRequestMatcher(req -> "GET".equals(req.getMethod()));
            // After the sign-in, the browser returns to the page of origin of the sign-in link or to the protected
            // page that needed it; without one, it lands on the start page (ADR-025, ADR-064).
            var landing = new LandingPageSuccessHandler(cache, auth -> HOME);
            CodexOidcAuthoritiesMapper authoritiesMapper = new CodexOidcAuthoritiesMapper(profileLogin, profiles);
            CodexOidcSignIn signIns = new CodexOidcSignIn(contextRepository, authoritiesMapper, sessionAuthentication,
                    notifications.getIfAvailable());
            // The ownership of the library counts here too (ADR-064), so the running sync merges in this chain as well.
            TorgCodexSecurityConfig.addLibrarySyncMerge(http, synchronizer, syncRegistry, syncProperties,
                    contextRepository);
            // The state of the profile of the session is read again on each request, before the authorization.
            TorgCodexSecurityConfig.addSessionState(http, sessionState);
            http.securityMatcher("/admin", "/admin/**")
                    .cors(c -> c.configurationSource(uiCors))
                    .securityContext(c -> c.securityContextRepository(contextRepository))
                    .requestCache(c -> c.requestCache(cache))
                    .csrf(c -> c.csrfTokenRepository(csrfTokenRepository)
                            .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler()))
                    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                    .exceptionHandling(e -> e
                            .authenticationEntryPoint((req, res, ex) -> res.sendRedirect(req.getContextPath() + START))
                            // A DriveThruRPG sign-in is no OIDC sign-in: it is led to the sign-in of the single
                            // sign-on; an OIDC user without the role gets 403, and so does a write without a valid
                            // CSRF token.
                            .accessDeniedHandler((req, res, ex) -> {
                                Authentication current = SecurityContextHolder.getContext().getAuthentication();
                                if (ex instanceof CsrfException || CodexSignIns.browserSso(current)) {
                                    res.setStatus(SC_FORBIDDEN);
                                } else {
                                    res.sendRedirect(req.getContextPath() + START);
                                }
                            }))
                    .oauth2Login(o -> o.loginPage(START)
                            .authorizationEndpoint(a -> a.baseUri(AUTHORIZATION_BASE))
                            .redirectionEndpoint(r -> r.baseUri(CALLBACK))
                            .userInfoEndpoint(u -> u.userAuthoritiesMapper(authoritiesMapper))
                            .successHandler((req, res, signIn) -> {
                                // One security context: the OIDC sign-in replaces a DriveThruRPG sign-in; a key of
                                // the profile loads its library in the background.
                                Authentication auth = signIns.store(signIn, req, res);
                                // The saved sign-in lives in the session, which therefore exists here.
                                req.getSession().removeAttribute(DriveThruSessionLifetimeFilter.SIGNED_IN_AT);
                                log.atInfo().addKeyValue("event.action", "sso-login")
                                        .log("OpenID Connect sign-in established.");
                                landing.onAuthenticationSuccess(req, res, auth);
                            })
                            .failureHandler((req, res, ex) -> {
                                log.atInfo().addKeyValue("event.action", "sso-login")
                                        .addKeyValue("event.outcome", "failure")
                                        .log("OpenID Connect sign-in failed.");
                                res.setStatus(SC_UNAUTHORIZED);
                            }))
                    // Sign-out only through POST /logout of the reader chain, which ends the whole session.
                    .logout(AbstractHttpConfigurer::disable)
                    // The sign-in link names the page of origin in the parameter returnTo (ADR-064).
                    .addFilterBefore(new LoginReturnToFilter(PathPatternRequestMatcher.pathPattern(
                            AUTHORIZATION_BASE + "/*"), CodexLoginReturnTo.PAGES),
                            OAuth2AuthorizationRequestRedirectFilter.class)
                    .addFilterBefore(new ActiveProfileFilter(profiles, callers), AuthorizationFilter.class)
                    .addFilterBefore(new UnavailableFilter(false), AuthorizationFilter.class)
                    .authorizeHttpRequests(a -> a
                            .requestMatchers(SYSTEM_INFORMATION, SYSTEM_INFORMATION + "/**")
                            .access(allow(auth -> CodexSignIns.browserSso(auth) && CodexSignIns.admin(auth)))
                            // Sends the factions and cosms again: chief editors and administrators (ADR-025).
                            .requestMatchers(CATALOG_EVENTS)
                            .access(allow(auth -> CodexSignIns.browserSso(auth)
                                    && ProfileCatalogRepeatPermission.permitted(auth)))
                            // The home of the admin surface leads an admin to the profiles, an editor to the catalog.
                            .requestMatchers(EDITORIAL_HOME, EDITORIAL_HOME + "/")
                            .access(allow(auth -> CodexSignIns.browserSso(auth)
                                    && (CodexSignIns.admin(auth) || CodexSignIns.editorial(auth))))
                            .anyRequest()
                            .access(allow(auth -> CodexSignIns.browserSso(auth) && CodexSignIns.editorial(auth))));
            log.info("Torg Codex admin browser security filter chain configured (order=-1, OIDC, one session).");
            return http.build();
        }
    }

    /** Without the profile {@code sso}: no OIDC sign-in, and both admin surfaces stay closed. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "torg.security", name = "enabled", havingValue = "false", matchIfMissing = true)
    static class Closed {
        @Bean
        @Order(API_CHAIN_ORDER)
        SecurityFilterChain adminApi(final HttpSecurity http) {
            return disabled(http.securityMatcher("/api/admin", "/api/admin/**"), SC_UNAUTHORIZED);
        }

        @Bean
        @Order(BROWSER_CHAIN_ORDER)
        SecurityFilterChain adminBrowser(final HttpSecurity http) {
            return disabled(http.securityMatcher("/admin", "/admin/**"), SC_FORBIDDEN);
        }
    }

    /**
     * Fail fast: a bearer token must name the client as audience (constitution V). The binder reads the list in every
     * form: a YAML list ({@code audiences[0]}, as the Helm chart writes it) and a comma-separated value.
     */
    static void requireAudience(final Environment environment) {
        List<String> audiences = Binder.get(environment).bind(AUDIENCES, Bindable.listOf(String.class))
                .orElse(List.of());
        if (audiences.stream().allMatch(a -> java.util.Objects.toString(a, "").isBlank())) {
            throw new IllegalStateException("torg.security.enabled needs " + AUDIENCES + " (the client id).");
        }
    }

    static AuthorizationManager<RequestAuthorizationContext> allow(final Predicate<Authentication> rule) {
        return (authentication, context) -> new AuthorizationDecision(rule.test(authentication.get()));
    }

    /**
     * Writes a machine-readable outcome of the admin API without protected details or redirects. Codes distinguish
     * missing ({@code unauthorized}) and rejected ({@code invalid-token}) credentials, operation denial
     * ({@code denied}) and an unavailable authorization service ({@code unavailable}).
     */
    static void problem(final HttpServletResponse res, final int status, final String code) throws IOException {
        res.setStatus(status);
        res.setHeader("Cache-Control", "private, no-store");
        res.setContentType(API_MEDIA_TYPE);
        res.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"Editorial access was not granted.\"}");
    }

    private static SecurityFilterChain disabled(final HttpSecurity http, final int status) {
        return http.requestCache(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.setStatus(status))
                        .accessDeniedHandler((req, res, ex) -> res.setStatus(status)))
                .authorizeHttpRequests(a -> a.anyRequest().denyAll()).build();
    }

    /** Whether a failure escaping the admin surfaces was caused by an unavailable authorization service. */
    static boolean unavailable(final Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof EditorialPermissionsPort.UnavailableException) {
                return true;
            }
        }
        return false;
    }

    /** Answers an unavailable authorization service with 503 instead of an error page (fail closed). */
    static final class UnavailableFilter extends OncePerRequestFilter {
        private final boolean api;

        UnavailableFilter(final boolean api) {
            this.api = api;
        }

        @Override
        protected void doFilterInternal(@NonNull final HttpServletRequest req, @NonNull final HttpServletResponse res,
                                        @NonNull final FilterChain chain) throws ServletException, IOException {
            try {
                chain.doFilter(req, res);
            } catch (ServletException | RuntimeException failure) {
                if (!unavailable(failure) || res.isCommitted()) {
                    throw failure;
                }
                if (api) {
                    problem(res, SC_SERVICE_UNAVAILABLE, "unavailable");
                } else {
                    res.setStatus(SC_SERVICE_UNAVAILABLE);
                }
            }
        }
    }

    /**
     * Refuses the admin pages to the OIDC sign-in of a profile that was closed or locked after the sign-in (ADR-064).
     * The check reads the own profile once per admin request; a failing read fails closed with 503.
     */
    static final class ActiveProfileFilter extends OncePerRequestFilter {
        private final UserProfileQuery profiles;
        private final SecurityCallerFactory callers;

        ActiveProfileFilter(final UserProfileQuery profiles, final SecurityCallerFactory callers) {
            this.profiles = profiles;
            this.callers = callers;
        }

        @Override
        protected void doFilterInternal(@NonNull final HttpServletRequest req, @NonNull final HttpServletResponse res,
                                        @NonNull final FilterChain chain) throws ServletException, IOException {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (CodexSignIns.browserSso(authentication) && CodexSignIns.profileId(authentication).isPresent()) {
                boolean active;
                try {
                    active = profiles.findOwn(callers.from(authentication)).map(UserProfile::isActive).orElse(false);
                } catch (RuntimeException failure) {
                    log.atWarn().addKeyValue("event.action", "admin-profile-check")
                            .addKeyValue("exceptionClass", failure.getClass().getName())
                            .log("User profile not readable; the admin page fails closed.");
                    res.setStatus(SC_SERVICE_UNAVAILABLE);
                    return;
                }
                if (!active) {
                    res.setStatus(SC_FORBIDDEN);
                    return;
                }
            }
            chain.doFilter(req, res);
        }
    }
}
