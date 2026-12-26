/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.dcis.security.UserProfileSyncAuthoritiesMapper;
import de.paladinsinn.torg.dcis.web.LoginFailureHandler;
import de.paladinsinn.torg.dcis.web.LoginRequiredEntryPoint;
import de.paladinsinn.torg.dcis.web.PageRequests;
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
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.time.Clock;

/**
 * Security of the DCIS (ADR-007, ADR-043): the REST API under {@code /api/**} is a stateless OAuth2 resource server
 * validating bearer JWTs or API keys of the user profiles in the header {@code X-API-Key} (ADR-061), the UI uses the
 * OIDC login with CSRF protection. Reading operatives, factions, and published missions is public, every write needs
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
        "/api/operative/*/history", "/api/cosms",
        // User profiles (ADR-056): list, detail, and history; the use cases decide which profiles a caller sees.
        // The own profile /api/user-profile/me is no UUID, so it needs a token.
        "/api/user-profile", "/api/user-profile/{id:[0-9a-fA-F-]{36}}",
        "/api/user-profile/{id:[0-9a-fA-F-]{36}}/history",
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
        "/torg/js/**", "/js/**", "/error"};

    /** The faction select box of the UI (ADR-043): public and without CSRF token, the only such request. */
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
        "/articles/*",
        // User profiles (ADR-056): list, details, and history are public; the use cases decide what a viewer sees.
        "/user-profile", "/user-profile/", "/user-profile/{id:[0-9a-fA-F-]{36}}",
        "/user-profile/{id:[0-9a-fA-F-]{36}}/history",
        // Decision points (ADR-062): the list, the timeline, rated ones with their missions; an unrated one answers
        // like a missing one.
        "/history", "/history/", "/history/timeline", "/history/{id:[0-9a-fA-F-]{36}}",
        "/history/{id:[0-9a-fA-F-]{36}}/missions"
    };

    /** The form to create a faction: below {@code /factions/*}, but not public. */
    static final String FACTION_FORM = "/factions/new";

    /** The claim of a Keycloak token that names its type. */
    static final String TOKEN_TYPE_CLAIM = "typ";
    /** The type of a Keycloak access token; an ID token has the type {@code ID}. */
    static final String ACCESS_TOKEN_TYPE = "Bearer";

    /**
     * @param groupClaim      the claim containing the Keycloak groups ({@code kp.sso.groups-claim}, set by the
     *                        microservice Helm chart).
     * @param roleGroupParent the parent group of the role groups ({@code kp.sso.role-group-parent}, set by the
     *                        microservice Helm chart); empty for top-level groups (ADR-056).
     * @return the mapper translating Keycloak groups into roles.
     */
    @Bean
    public KeycloakGroupAuthoritiesMapper keycloakGroupAuthoritiesMapper(
            @Value("${kp.sso.groups-claim:" + KeycloakGroupAuthoritiesMapper.DEFAULT_GROUP_CLAIM + "}")
            final String groupClaim,
            @Value("${kp.sso.role-group-parent:}") final String roleGroupParent) {
        // Closed list (ADR-056): only the role groups at their exact path grant roles; every other group grants none.
        return new KeycloakGroupAuthoritiesMapper(groupClaim, roleGroupParent);
    }

    /**
     * Spring Boot adds this validator to the JWT decoder of the REST API. The audience of the bearer tokens is the
     * client id of the DCIS, which the ID tokens of the login carry as well; only an access token, whose claim
     * {@value #TOKEN_TYPE_CLAIM} is {@value #ACCESS_TOKEN_TYPE}, passes (ADR-007).
     *
     * @return the validator that accepts only access tokens.
     */
    @Bean
    public OAuth2TokenValidator<Jwt> dcisAccessTokenValidator() {
        return new JwtClaimValidator<String>(TOKEN_TYPE_CLAIM, ACCESS_TOKEN_TYPE::equals);
    }

    /**
     * @param mapper   the mapper translating Keycloak groups into roles.
     * @param profiles the resolver of the user profiles of bearer tokens (ADR-056), if the user profiles are
     *                 configured.
     * @return the converter translating bearer tokens into authentications.
     */
    @Bean
    public KeycloakGroupJwtAuthenticationConverter keycloakGroupJwtAuthenticationConverter(
            final KeycloakGroupAuthoritiesMapper mapper, final ObjectProvider<BearerTokenProfileResolver> profiles) {
        return new KeycloakGroupJwtAuthenticationConverter(mapper, profiles.getIfAvailable());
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
     * @param apiKeys   the authentication with API keys (ADR-061), if the API keys are configured.
     * @param apiKeyRateLimits the rate limit of the API keys (ADR-061); a limiter with the system clock if none is
     *                  configured.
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
            final KeycloakGroupJwtAuthenticationConverter converter,
            final ObjectProvider<ApiKeyLogin> apiKeys,
            final ObjectProvider<ApiKeyRateLimiter> apiKeyRateLimits
    ) {
        http.securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, PUBLIC_API_READS).permitAll()
                        .requestMatchers(SYSTEM_INFORMATION_API).hasRole("ADMIN")
                        .requestMatchers(FACTION_API).hasAnyRole(FACTION_MAINTAINERS)
                        .anyRequest().authenticated());

        // API keys of the user profiles (ADR-061): checked before the bearer token, only in this stateless chain.
        ApiKeyLogin apiKeyLogin = apiKeys.getIfAvailable();
        if (apiKeyLogin != null) {
            log.info("API keys enabled for the REST API.");
            ApiKeyRateLimiter limiter = apiKeyRateLimits.getIfAvailable(() -> new ApiKeyRateLimiter(Clock.systemUTC()));
            http.addFilterBefore(new ApiKeyAuthenticationFilter(apiKeyLogin, limiter),
                    BearerTokenAuthenticationFilter.class);
        }

        if (decoders.getIfAvailable() != null) {
            log.info("Bearer token validation enabled for the REST API.");
            http.oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)));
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
     * @param mapper        the group to role mapper that also synchronizes the user profile (ADR-056).
     * @return the security filter chain of the UI.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain dcisSecurityFilterChain(
            final HttpSecurity http,
            final ObjectProvider<ClientRegistrationRepository> registrations,
            final UserProfileSyncAuthoritiesMapper mapper
    ) {
        // The faction select box stores a view preference in the session and changes no data; anonymous visitors use
        // it without a CSRF token, so viewing a page never needs a token (and a session). Only this request is exempt.
        RequestMatcher factionSelection = PathPatternRequestMatcher.pathPattern(HttpMethod.POST, FACTION_SELECTION);
        http.csrf(csrf -> csrf
                        .csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                        .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers(factionSelection))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(factionSelection).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_RESOURCES).permitAll()
                        .requestMatchers(HttpMethod.GET, FACTION_FORM).authenticated()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                        .anyRequest().authenticated());

        // A page that needs a login leads to the home page with a notification that offers the login, with and without
        // an identity provider; other requests answer 401. The explicit entry point also replaces the redirect of
        // oauth2Login to the identity provider. Only page requests are saved, so the login returns to a page and never
        // to a fragment of HTMX or a static resource.
        http.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(new LoginRequiredEntryPoint()))
                .requestCache(cache -> cache.requestCache(savedPages()));

        if (registrations.getIfAvailable() != null) {
            log.info("OIDC login enabled.");
            // A failed login leads to the home page with a notification, instead of the default /login?error, which
            // answers a bare 401 in the DCIS.
            http.oauth2Login(login -> login.userInfoEndpoint(userInfo -> userInfo.userAuthoritiesMapper(mapper))
                            .failureHandler(new LoginFailureHandler()))
                    // The logout also ends the session at the identity provider (RP-initiated logout).
                    .logout(logout -> logout.logoutSuccessHandler(
                            DcisLogoutSuccess.handler(registrations.getObject())));
        } else {
            log.warn("No OIDC client registration configured; DCIS denies all non-public requests.");
        }

        return http.build();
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
