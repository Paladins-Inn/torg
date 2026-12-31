/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.i18n.consent.CookieConsentController;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.LandingPageSuccessHandler;
import de.paladinsinn.torg.core.security.security.LoginReturnToFilter;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.ProfileSessionStateFilter;
import de.paladinsinn.torg.core.security.security.ProfileUnavailableFilter;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.LoginFailureHandler;
import de.paladinsinn.torg.dcis.web.LoginRequiredEntryPoint;
import de.paladinsinn.torg.dcis.web.PageRequests;
import de.paladinsinn.torg.dcis.web.model.Frame;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.util.List;


/**
 * Security of the DCIS (ADR-007, ADR-043, ADR-064): the REST API under {@code /api/**} is a stateless OAuth2 resource
 * server validating bearer JWTs or API keys of the user profiles in the header {@code X-API-Key} (ADR-061), the UI uses
 * the OIDC login with CSRF protection. The building blocks come from torg-security: the login mapper that creates and
 * synchronizes the shared user profile, the converter of the bearer tokens, and the filter of the API keys; the DCIS
 * composes them into its two filter chains. With the profile {@code sso}, a missing audience or client registration
 * stops the start (fail fast, constitution V). Reading operatives, factions, and published missions is public, every write needs
 * a login, and only {@code ORGA} and {@code ADMIN} write factions. Without an identity provider the DCIS fails closed:
 * everything that is not public is denied. A page of the UI that needs a login leads to the home page with a
 * notification ({@link LoginRequiredEntryPoint}), and so does a failed login
 * ({@link LoginFailureHandler}); the REST API answers 401.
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
        "/api/factions", "/api/faction", "/api/faction/*", "/api/operative", "/api/operative/*",
        "/api/operative/*/history", "/api/operative/*/history/*/changes", "/api/cosms",
        // The campaign with its current Core Earth Date (ADR-062); ORGA and ADMIN change it.
        "/api/campaign",
        // User profiles (ADR-056): list, detail, and history; the use cases decide which profiles a caller sees.
        // The own profile /api/user-profile/me is no UUID, so it needs a token.
        "/api/user-profile", "/api/user-profile/{id:[0-9a-fA-F-]{36}}",
        "/api/user-profile/{id:[0-9a-fA-F-]{36}}/history", "/api/user-profile/{id:[0-9a-fA-F-]{36}}/history/*/changes",
        // The operatives and the commander factions of a profile are public like the profile (ADR-056); the use case
        // answers 404 for a hidden profile.
        "/api/user-profile/{id:[0-9a-fA-F-]{36}}/operatives",
        "/api/user-profile/{id:[0-9a-fA-F-]{36}}/commander-factions",
        // Missions: published missions are public; the use cases decide which missions a caller sees.
        "/api/mission", "/api/mission/{id:[0-9a-fA-F-]{36}}",
        // Decision points (ADR-062): rated ones are public with their missions and evaluation numbers; the use cases
        // answer 404 for an unrated one. Rows and operatives need ORGA, JUDGE, or ADMIN. The XP balances are public.
        "/api/history", "/api/history/{id:[0-9a-fA-F-]{36}}",
        "/api/history/{id:[0-9a-fA-F-]{36}}/evaluation", "/api/history/{id:[0-9a-fA-F-]{36}}/missions",
        "/api/faction/*/xp"
    };

    /** The faction resource (ADR-043): every request that is no read needs one of {@link #FACTION_MAINTAINERS}. */
    static final String[] FACTION_API = {"/api/faction", "/api/faction/*", "/api/faction/*/images/*"};

    /** The shared system information (ADR-059): every request, reads included, needs the role ADMIN. */
    static final String SYSTEM_INFORMATION_API = "/api/system-information/**";

    /** The roles that create, change, and delete factions: the privileged roles of the use cases. */
    static final String[] FACTION_MAINTAINERS = OperativeCaller.PRIVILEGED_ROLES.stream().sorted()
            .toArray(String[]::new);

    /** Static resources of the UI, the time zone script of torg-i18n (ADR-044), and the images (ADR-042). */
    static final String[] PUBLIC_RESOURCES = {"/images/**", "/webjars/**", "/themes/**", "/torg/flags/**",
        "/torg/js/**", "/torg/css/**", "/js/**", "/error",
        // The cookie settings (ADR-067).
        CookieConsentController.PATH, CookieConsentController.FRAGMENT_PATH,
        // The sitemap and the robots rules (ADR-069).
        "/sitemap.xml", "/robots.txt"};

    /** The faction select box of the UI (ADR-043): public and without CSRF token, like the choice of the cookies. */
    static final String FACTION_SELECTION = "/faction";

    /**
     * Root, list, read-only detail pages, the history fragment (ADR-053), and the file-based articles (ADR-054) of
     * the UI. The tenant is never part of a URL (ADR-043); the registration page {@code /operative/new} is not public. Published
     * missions are public like operatives; briefings, debriefs, and the pages of commanders need a login.
     */
    static final String[] PUBLIC_PAGES = {
        "/", "/operative", "/operative/", "/operative/{id:[0-9a-fA-F-]{36}}",
        "/operative/{id:[0-9a-fA-F-]{36}}/history", "/factions", "/factions/", "/factions/*", "/factions/*/history",
        "/missions", "/missions/", "/missions/{id:[0-9a-fA-F-]{36}}", "/missions/{id:[0-9a-fA-F-]{36}}/history",
        // The changed values of a history entry (ADR-066), public like the history itself.
        "/operative/{id:[0-9a-fA-F-]{36}}/history/*/changes", "/factions/*/history/*/changes",
        "/missions/{id:[0-9a-fA-F-]{36}}/history/*/changes",
        "/articles/*",
        // User profiles (ADR-056): list, details, and history are public; the use cases decide what a viewer sees.
        "/user-profile", "/user-profile/", "/user-profile/{id:[0-9a-fA-F-]{36}}",
        "/user-profile/{id:[0-9a-fA-F-]{36}}/history", "/user-profile/{id:[0-9a-fA-F-]{36}}/history/*/changes",
        // The Operatives tab of a profile (ADR-056, ADR-064): public like the operatives; the loader of the shared page
        // and the tiles of the DCIS.
        "/user-profile/{id:[0-9a-fA-F-]{36}}/tabs/operatives", "/user-profile/{id:[0-9a-fA-F-]{36}}/operatives",
        // The Commander factions tab, public like the profile; only the form needs a login.
        "/user-profile/{id:[0-9a-fA-F-]{36}}/tabs/commander-factions",
        "/user-profile/{id:[0-9a-fA-F-]{36}}/commander-factions",
        // Decision points (ADR-062): the list, the timeline, rated ones with their missions; an unrated one answers
        // like a missing one.
        "/history", "/history/", "/history/timeline", "/history/{id:[0-9a-fA-F-]{36}}",
        "/history/{id:[0-9a-fA-F-]{36}}/missions"
    };

    /** The profile of the single sign-on (ADR-027, ADR-064). */
    static final String SSO_PROFILE = "sso";
    /** The audiences of the bearer tokens; the Helm chart sets the client id. */
    static final String AUDIENCES = "spring.security.oauth2.resourceserver.jwt.audiences";
    /** The start of the OIDC login of Spring Security for each client registration. */
    static final String LOGIN_START = "/oauth2/authorization/*";

    /** The check of the profile state of the web sessions of torg-security (ADR-064); {@code null} if switched off. */
    private ProfileSessionState sessionState;

    /**
     * @param sessionStates the check of the profile state of web sessions, if {@code torg.security.session-state}
     *                      is enabled: a profile locked or closed during a session loses its roles and its ownership.
     */
    @Autowired
    void setSessionState(final ObjectProvider<ProfileSessionState> sessionStates) {
        this.sessionState = sessionStates.getIfAvailable();
    }

    /**
     * @return the factory translating the authentication into the use-case caller, with the id of the shared user
     *         profile of the caller (ADR-064).
     */
    @Bean
    public OperativeCallerFactory operativeCallerFactory() {
        return new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf);
    }

    /**
     * The REST API: stateless, no CSRF (bearer tokens are not sent by browsers on their own).
     *
     * @param http        the security builder.
     * @param decoders    the JWT decoder, if an issuer is configured.
     * @param converter   the converter of validated tokens of torg-security; it resolves the shared user profile.
     * @param apiKeys     the filter of the API keys of the user profiles of torg-security (ADR-061, ADR-064).
     * @param environment the environment, for the fail-fast check of the profile {@code sso}.
     * @return the security filter chain of the REST API.
     */
    @Bean
    @Order(1)
    // java:S4502: the REST API is a stateless resource server that accepts only bearer JWTs in the Authorization
    // header and API keys in the header X-API-Key, which a browser never sends on its own. A forged cross-site
    // request therefore carries no credential.
    @SuppressWarnings("java:S4502")
    public SecurityFilterChain dcisApiSecurityFilterChain(
            final HttpSecurity http,
            final ObjectProvider<JwtDecoder> decoders,
            final RoleGroupJwtAuthenticationConverter converter,
            final ApiKeyAuthenticationFilterFactory apiKeys,
            final Environment environment
    ) {
        boolean sso = environment.matchesProfiles(SSO_PROFILE);
        if (sso) {
            requireAudience(environment);
        }
        http.securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, PUBLIC_API_READS).permitAll()
                        .requestMatchers(SYSTEM_INFORMATION_API).hasRole("ADMIN")
                        .requestMatchers(FACTION_API).hasAnyRole(FACTION_MAINTAINERS)
                        // A locked or closed profile writes nothing (ADR-064).
                        .anyRequest().access(new InactiveProfileWrites()))
                // API keys of the user profiles (ADR-061): checked before the bearer token, only in this chain.
                .addFilterBefore(apiKeys.create(), BearerTokenAuthenticationFilter.class)
                // A valid token whose user profile is not available answers 503: a temporary failure (ADR-064).
                .addFilterBefore(new ProfileUnavailableFilter(), BearerTokenAuthenticationFilter.class);

        if (decoders.getIfAvailable() != null) {
            log.info("Bearer token validation enabled for the REST API.");
            http.oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)));
        } else if (sso) {
            throw new IllegalStateException("The profile sso needs the JWT decoder of the resource server.");
        } else {
            log.warn("No JWT issuer configured; the REST API denies all non-public requests without an API key.");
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
     * @param mapper        the login mapper of torg-security that creates and synchronizes the shared user profile
     *                      (ADR-056, ADR-064).
     * @param environment   the environment, for the fail-fast check of the profile {@code sso}.
     * @return the security filter chain of the UI.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain dcisSecurityFilterChain(
            final HttpSecurity http,
            final ObjectProvider<ClientRegistrationRepository> registrations,
            final UserProfileLoginAuthoritiesMapper mapper,
            final Environment environment
    ) {
        // The faction select box stores a view preference in the session and changes no data; anonymous visitors use
        // it without a CSRF token, so viewing a page never needs a token (and a session). The choice of the cookies
        // changes only cookies of the visitor and is exempt for the same reason (ADR-067). No other request is exempt.
        RequestMatcher factionSelection = PathPatternRequestMatcher.pathPattern(HttpMethod.POST, FACTION_SELECTION);
        RequestMatcher cookieChoice =
                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CookieConsentController.PATH);
        exemptFromCsrfToken(http, factionSelection, cookieChoice);
        http.csrf(csrf -> csrf
                        .csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                        .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler()))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(factionSelection, cookieChoice).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_RESOURCES).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                        // A locked or closed profile writes nothing (ADR-064).
                        .anyRequest().access(new InactiveProfileWrites()));

        // A page that needs a login leads to the home page with a notification that offers the login, with and without
        // an identity provider; other requests answer 401. The explicit entry point also replaces the redirect of
        // oauth2Login to the identity provider. Only page requests are saved, so the login returns to a page and never
        // to a fragment of HTMX or a static resource.
        if (sessionState != null) {
            // The state of the profile of the session is read again on each request, before the authorization.
            http.addFilterBefore(new ProfileSessionStateFilter(sessionState), AuthorizationFilter.class);
        }

        RequestCache savedPages = savedPages();
        http.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(new LoginRequiredEntryPoint()))
                .requestCache(cache -> cache.requestCache(savedPages));

        if (registrations.getIfAvailable() != null) {
            log.info("OIDC login enabled.");
            // A failed login leads to the home page with a notification, instead of the default /login?error, which
            // answers a bare 401 in the DCIS.
            // The login link names the page of origin in the parameter returnTo; after the login, the browser returns
            // to it, or else to the saved page that needed the login, or else to the home page (ADR-043, ADR-064).
            http.addFilterBefore(new LoginReturnToFilter(PathPatternRequestMatcher.pathPattern(LOGIN_START),
                            PageRequests.LOGIN_RETURN_TO), OAuth2AuthorizationRequestRedirectFilter.class)
                    .oauth2Login(login -> login.userInfoEndpoint(userInfo -> userInfo.userAuthoritiesMapper(mapper))
                            .successHandler(new LandingPageSuccessHandler(savedPages, auth -> Frame.HOME))
                            .failureHandler(new LoginFailureHandler()))
                    // The logout also ends the session at the identity provider (RP-initiated logout).
                    .logout(logout -> logout.logoutSuccessHandler(
                            DcisLogoutSuccess.handler(registrations.getObject())));
        } else if (environment.matchesProfiles(SSO_PROFILE)) {
            throw new IllegalStateException("The profile sso needs the OIDC client registration sso.");
        } else {
            log.warn("No OIDC client registration configured; DCIS denies all non-public requests.");
        }

        return http.build();
    }

    /**
     * Exempts the faction select box (ADR-043) and the choice of the cookies (ADR-067) from the CSRF token.
     *
     * @param http     the security builder.
     * @param requests the two requests.
     */
    // java:S4502: the requests change only a view preference of the session and cookies of the visitor, no data; the
    // session cookie has SameSite=Lax, and a token would create a session for an anonymous visitor.
    @SuppressWarnings("java:S4502")
    private static void exemptFromCsrfToken(final HttpSecurity http, final RequestMatcher... requests) {
        http.csrf(csrf -> csrf.ignoringRequestMatchers(requests));
    }

    /**
     * Fail fast: a bearer token must name the client as audience (constitution V). The binder reads the list in every
     * form: a YAML list ({@code audiences[0]}, as the Helm chart writes it) and a comma-separated value.
     *
     * @param environment the environment.
     */
    static void requireAudience(final Environment environment) {
        List<String> audiences = Binder.get(environment).bind(AUDIENCES, Bindable.listOf(String.class))
                .orElse(List.of());
        if (audiences.stream().allMatch(audience -> java.util.Objects.toString(audience, "").isBlank())) {
            throw new IllegalStateException("The profile sso needs " + AUDIENCES + " (the client id).");
        }
    }

    /**
     * @return the cache of the request that needed a login: a GET request of a page, without HTMX.
     */
    static RequestCache savedPages() {
        HttpSessionRequestCache cache = new HttpSessionRequestCache();
        cache.setRequestMatcher(request -> HttpMethod.GET.matches(request.getMethod())
                && PageRequests.isPage(request) && !PageRequests.isHtmx(request));
        return cache;
    }
}
