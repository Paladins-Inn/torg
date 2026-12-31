/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.core.i18n.consent.CookieConsentController;
import de.paladinsinn.torg.core.security.autoconfigure.RoleScopeSource;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.ProfileSessionStateFilter;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.authentication.logout.SimpleUrlLogoutSuccessHandler;

import java.util.Map;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Security of Core Earth News (ADR-007, ADR-064, ADR-065): one filter chain for the web UI. The pages of the readers
 * are public and need no session. The editor pages below {@code /editor} need an OpenID Connect login with an editor
 * role, the admin pages below {@code /admin} one with the role {@code admin} (ADR-059). The profile pages of
 * {@code torg-security} below {@code /user-profile} need a login with a user profile, with or without a role; the use
 * cases decide what the user sees there. All of them have CSRF protection.
 *
 * <p>The login mapper of {@code torg-security} creates the user profile and maps the group {@code /<parent>/editor} to
 * the fixed role {@code editor}, the group {@code /<parent>/admin} to the fixed role {@code admin}, and the groups
 * {@code /<parent>/editor/<faction-slug>} to the scoped family {@code editor}, whose closed list of scopes is the
 * faction catalogue. The check of the profile state of {@code torg-security} runs before the authorization, so a
 * profile locked or closed during a session loses the editor area and the admin pages on the next request.</p>
 *
 * <p>CEN has no REST API and no API keys: the REST API of the system information of {@code torg-content} is denied like
 * every other path that is not named here. Without an identity provider CEN fails closed: everything that is not public
 * is denied.</p>
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class CenSecurityConfig {
    /** Actuator endpoints that are accessible without login (ADR-039). */
    static final String[] PUBLIC_PATHS = {
        "/actuator/health", "/actuator/health/**", "/actuator/info", "/actuator/prometheus"
    };

    /**
     * The pages of the readers, the static resources, the logo and icons of the site, the images (ADR-042), the
     * file-based articles (ADR-054), the sitemap, and the robots rules (ADR-069).
     */
    static final String[] PUBLIC_PAGES = {
        "/", "/news/*", "/category/*", "/articles/*", "/images/**", "/css/**", "/js/**",
        "/webjars/**", "/torg/**", "/brand/**", "/ai/**", "/favicon.ico", "/favicon.svg", "/apple-touch-icon.png", "/manifest.webmanifest", "/error",
        // The sitemap and the robots rules (ADR-069).
        "/sitemap.xml", "/robots.txt"
    };

    /**
     * The page that answers a refused request of a signed-in user (HTTP 403). The filter chain forwards to it; nobody
     * opens it directly.
     */
    public static final String ACCESS_DENIED = "/access-denied";

    /** The editor area. */
    static final String EDITOR_PAGES = "/editor/**";

    /** The pages of the administrators: the system information (ADR-059). */
    static final String ADMIN_PAGES = "/admin/**";

    /** The pages of the user profiles (ADR-064). */
    static final String[] PROFILE_PAGES = {"/user-profile", "/user-profile/**"};

    /** The pages of the API keys of the profiles: CEN has no REST API and no API keys. */
    static final String[] API_KEY_PAGES = {"/user-profile/*/api-keys", "/user-profile/*/api-keys/**"};

    /** The profile of the single sign-on (ADR-027, ADR-064). */
    static final String SSO_PROFILE = "sso";

    /**
     * @param factions the faction catalogue.
     * @return the factory of the editors of the use cases.
     */
    @Bean
    public EditorCallerFactory cenEditorCallerFactory(final FactionCatalogue factions) {
        return new EditorCallerFactory(factions);
    }

    /**
     * @param factions the faction catalogue.
     * @return the closed list of the scopes of the family {@code editor} of {@code torg-security}: the factions of the
     *         catalogue, so only {@code /<parent>/editor/<faction-slug>} of a known faction grants a faction role.
     */
    @Bean
    public RoleScopeSource cenEditorScopes(final FactionCatalogue factions) {
        return () -> Map.of(EditorCallerFactory.EDITOR_ROLE, factions.slugs());
    }

    /**
     * @param registrations the OIDC client registrations, if configured.
     * @return the end of a sign-out: with an identity provider, its session ends too; the browser returns to the main
     *         page.
     */
    @Bean
    public LogoutSuccessHandler cenLogoutSuccessHandler(
            final ObjectProvider<ClientRegistrationRepository> registrations) {
        ClientRegistrationRepository repository = registrations.getIfAvailable();
        if (repository == null) {
            return new SimpleUrlLogoutSuccessHandler();
        }
        OidcClientInitiatedLogoutSuccessHandler handler = new OidcClientInitiatedLogoutSuccessHandler(repository);
        handler.setPostLogoutRedirectUri("{baseUrl}/");
        handler.setDefaultTargetUrl("/");
        return handler;
    }

    /**
     * The web UI: public pages, editor, admin, and profile pages with OIDC login and CSRF protection.
     *
     * @param http          the security builder.
     * @param registrations the OIDC client registrations, if configured.
     * @param login         the login mapper of {@code torg-security}.
     * @param signedOut     the end of a sign-out.
     * @param callers       the factory of the editors.
     * @param environment   the environment, for the fail-fast check of the profile {@code sso}.
     * @param sessionStates the check of the profile state of web sessions, if {@code torg.security.session-state} is
     *                      enabled: a profile locked or closed during a session loses its roles on the next request.
     * @return the security filter chain.
     */
    @Bean
    @SuppressWarnings("java:S107") // the chain combines the login, the roles, and the state of the profile
    public SecurityFilterChain cenSecurityFilterChain(final HttpSecurity http,
                                                      final ObjectProvider<ClientRegistrationRepository> registrations,
                                                      final UserProfileLoginAuthoritiesMapper login,
                                                      final LogoutSuccessHandler signedOut,
                                                      final EditorCallerFactory callers,
                                                      final Environment environment,
                                                      final ObjectProvider<ProfileSessionState> sessionStates) {
        RequestMatcher cookieChoice =
                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CookieConsentController.PATH);
        exemptFromCsrfToken(http, cookieChoice);
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers(PUBLIC_PATHS).permitAll()
                .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                .requestMatchers(cookieChoice).permitAll()
                .requestMatchers(EDITOR_PAGES).access(editorsOnly(callers))
                .requestMatchers(ADMIN_PAGES).access(adminsOnly())
                .requestMatchers(API_KEY_PAGES).denyAll()
                .requestMatchers(CenSecurityConfig::showsRefusal).permitAll()
                .requestMatchers(PROFILE_PAGES).access(profilesOnly())
                .anyRequest().denyAll());

        // A refused request gets the page of CEN with the status 403 instead of the bare page of the server.
        AccessDeniedHandlerImpl refused = new AccessDeniedHandlerImpl();
        refused.setErrorPage(ACCESS_DENIED);
        http.exceptionHandling(exceptions -> exceptions.accessDeniedHandler(refused));

        // The state of the profile of the session is read again on each request, before the authorization.
        sessionStates.ifAvailable(sessionState ->
                http.addFilterBefore(new ProfileSessionStateFilter(sessionState), AuthorizationFilter.class));

        ClientRegistrationRepository repository = registrations.getIfAvailable();
        if (oidcLogin(repository, environment)) {
            http.oauth2Login(oauth -> oauth.userInfoEndpoint(userInfo ->
                            userInfo.userAuthoritiesMapper(login)))
                    .logout(logout -> logout.logoutSuccessHandler(signedOut));
        }
        return http.build();
    }

    /**
     * Exempts the choice of the cookies from the CSRF token, and nothing else (ADR-067).
     *
     * @param http         the security builder.
     * @param cookieChoice the request that stores the choice.
     */
    // java:S4502: the request changes only cookies of the visitor and refuses a request of another site; a token would
    // create a session for an anonymous visitor.
    @SuppressWarnings("java:S4502")
    private static void exemptFromCsrfToken(final HttpSecurity http, final RequestMatcher cookieChoice) {
        http.csrf(csrf -> csrf.ignoringRequestMatchers(cookieChoice));
    }

    /**
     * The filter chain also checks a forward, so the page of a refused request is open to the forward and to nothing
     * else.
     *
     * @param request the request.
     * @return {@code true} for the forward of a refused request to {@link #ACCESS_DENIED}.
     */
    static boolean showsRefusal(final HttpServletRequest request) {
        return request.getDispatcherType() == DispatcherType.FORWARD
                && (request.getContextPath() + ACCESS_DENIED).equals(request.getRequestURI());
    }

    /**
     * Decides whether the editors sign in with OpenID Connect.
     *
     * @param repository  the OIDC client registrations, or {@code null}.
     * @param environment the environment.
     * @return {@code true} if a client registration exists; {@code false} without one, so CEN fails closed.
     * @throws IllegalStateException if the profile {@code sso} is active without a client registration.
     */
    static boolean oidcLogin(final ClientRegistrationRepository repository, final Environment environment) {
        if (repository != null) {
            log.info("OIDC login of the editors enabled.");
            return true;
        }
        if (environment.matchesProfiles(SSO_PROFILE)) {
            throw new IllegalStateException("The profile sso needs the OIDC client registration sso.");
        }
        log.warn("No OIDC client registration configured; CEN denies all non-public requests.");
        return false;
    }

    /**
     * @param callers the factory of the editors.
     * @return the decision that grants the editor pages to editors of at least one faction.
     */
    static AuthorizationManager<RequestAuthorizationContext> editorsOnly(final EditorCallerFactory callers) {
        return (authentication, context) -> new AuthorizationDecision(callers.from(authentication.get()).isEditor());
    }

    /**
     * @return the decision that grants the admin pages to administrators; an editor without the role gets no access.
     */
    static AuthorizationManager<RequestAuthorizationContext> adminsOnly() {
        return (authentication, context) -> new AuthorizationDecision(AdminRole.isHeldBy(authentication.get()));
    }

    /**
     * @return the decision that grants the profile pages to every signed-in user with a user profile, also to one
     *         without a role of CEN and to one whose profile is locked or closed, like in the other applications.
     */
    static AuthorizationManager<RequestAuthorizationContext> profilesOnly() {
        return (authentication, context) -> new AuthorizationDecision(authentication.get().getAuthorities().stream()
                .anyMatch(UserProfileAuthority.class::isInstance));
    }
}
