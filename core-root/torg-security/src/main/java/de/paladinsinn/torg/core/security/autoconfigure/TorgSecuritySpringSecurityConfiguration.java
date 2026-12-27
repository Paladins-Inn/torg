/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.security.keycloak.KeycloakAdminRoleAdapter;
import de.paladinsinn.torg.core.security.keycloak.UnconfiguredRoleAdapter;
import de.paladinsinn.torg.core.security.security.AccessTokenValidators;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.core.security.security.ProfileChangeListener;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.RoleGroupAuthorities;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * The Spring Security building blocks and the Keycloak adapter of the shared security function (ADR-064), imported by
 * {@link TorgSecurityAutoConfiguration}. The applications build their security filter chains from these beans; this
 * configuration defines no chain. Every bean backs off if the application defines its own.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TorgSecurityKeycloakProperties.class)
public class TorgSecuritySpringSecurityConfiguration {
    /** The bean name of the validator of the token type. */
    public static final String BEARER_TOKEN_TYPE_VALIDATOR = "torgBearerTokenTypeValidator";
    static final String USER_NAME_ATTRIBUTE = "spring.security.oauth2.client.provider."
            + TorgSecurityStartupCheck.REGISTRATION + ".user-name-attribute";
    static final String DEFAULT_REALM = "torg";
    /** The prefix of the check of the profile state of web sessions. */
    static final String SESSION_STATE = "torg.security.session-state";

    @Bean
    TorgSecurityStartupCheck torgSecurityStartupCheck(final Environment environment,
                                                      final TorgEncryptionProperties encryption) {
        return TorgSecurityStartupCheck.check(environment, encryption);
    }

    @Bean
    @ConditionalOnMissingBean
    IdentityProviderRolePort torgIdentityProviderRolePort(final Environment environment,
                                                          final RoleGroupMapping mapping,
                                                          final TorgSecurityKeycloakProperties keycloak,
                                                          final ObjectProvider<Clock> clock) {
        if (!TorgSecurityStartupCheck.ssoClientConfigured(environment)) {
            log.info("No SSO client configured; roles cannot be changed at the identity provider.");
            return new UnconfiguredRoleAdapter();
        }
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(keycloak.getTimeout()).build());
        requests.setReadTimeout(keycloak.getTimeout());
        return new KeycloakAdminRoleAdapter(RestClient.builder().requestFactory(requests).build(),
                environment.getProperty(TorgSecurityStartupCheck.ISSUER),
                environment.getProperty(TorgSecurityStartupCheck.CLIENT_ID),
                environment.getProperty(TorgSecurityStartupCheck.CLIENT_SECRET),
                mapping, clock.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    @ConditionalOnMissingBean
    RoleGroupAuthorities torgRoleGroupAuthorities(final RoleGroupMapping mapping, final KpSsoProperties sso) {
        return new RoleGroupAuthorities(mapping, sso.getGroupsClaim());
    }

    @Bean
    @ConditionalOnMissingBean
    UserProfileLoginAuthoritiesMapper torgUserProfileLoginAuthoritiesMapper(
            final RoleGroupAuthorities groups, final UserProfileLogin login, final Environment environment,
            final ObjectProvider<LoginTimeZoneSource> timeZone) {
        return new UserProfileLoginAuthoritiesMapper(groups, login,
                environment.getProperty(USER_NAME_ATTRIBUTE, RoleGroupJwtAuthenticationConverter.PRINCIPAL_CLAIM),
                timeZone.getIfAvailable(() -> Optional::empty));
    }

    @Bean
    @ConditionalOnMissingBean
    BearerTokenProfileResolver torgBearerTokenProfileResolver(final UserProfileLogin login,
                                                              final Environment environment,
                                                              final ObjectProvider<Clock> clock) {
        return new BearerTokenProfileResolver(login, BearerTokenProfileResolver.DEFAULT_CAPACITY,
                BearerTokenProfileResolver.DEFAULT_MAX_AGE, failureGrace(environment),
                clock.getIfAvailable(Clock::systemUTC));
    }

    /** The grace counts for web sessions and bearer tokens, also without the check of the web sessions. */
    private static Duration failureGrace(final Environment environment) {
        String grace = environment.getProperty(SESSION_STATE + ".failure-grace");
        return grace == null ? ProfileSessionState.DEFAULT_FAILURE_GRACE : Duration.parse(grace);
    }

    @Bean
    @ConditionalOnMissingBean
    ProfileChangeListener torgProfileChangeListener(final BearerTokenProfileResolver tokens,
                                                    final ObjectProvider<ProfileSessionState> sessions) {
        return new ProfileChangeListener(List.of(tokens::forget,
                profileId -> sessions.ifAvailable(state -> state.forget(profileId))));
    }

    @Bean
    @ConditionalOnMissingBean
    RoleGroupJwtAuthenticationConverter torgRoleGroupJwtAuthenticationConverter(
            final RoleGroupAuthorities groups, final BearerTokenProfileResolver profiles) {
        return new RoleGroupJwtAuthenticationConverter(groups, profiles);
    }

    @Bean(BEARER_TOKEN_TYPE_VALIDATOR)
    @ConditionalOnMissingBean(name = BEARER_TOKEN_TYPE_VALIDATOR)
    OAuth2TokenValidator<Jwt> torgBearerTokenTypeValidator() {
        return AccessTokenValidators.bearerTokenType();
    }

    @Bean
    @ConditionalOnMissingBean
    ApiKeyAuthenticationFilterFactory torgApiKeyAuthenticationFilterFactory(
            final ApiKeyLogin login, final ApiKeyRateLimiter limiter, final RoleCatalogue catalogue,
            final Environment environment) {
        return new ApiKeyAuthenticationFilterFactory(login, limiter, catalogue,
                environment.getProperty("spring.application.name", DEFAULT_REALM));
    }

    @Bean
    @ConditionalOnMissingBean
    SecurityCallerFactory torgSecurityCallerFactory(final RoleCatalogue catalogue) {
        return new SecurityCallerFactory(catalogue);
    }

    /**
     * The check of the profile state of web sessions (opt-in with {@code torg.security.session-state.enabled}): a
     * profile locked or closed during a session loses its roles and its ownership, and a session loses each role that its
     * profile no longer holds, within {@code torg.security.session-state.max-age} (default one minute). The application
     * adds the
     * {@link de.paladinsinn.torg.core.security.security.ProfileSessionStateFilter} to its web chain.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = SESSION_STATE, name = "enabled", havingValue = "true")
    ProfileSessionState torgProfileSessionState(final UserProfileQuery query, final SecurityCallerFactory callers,
                                                final RoleCatalogue catalogue, final Environment environment,
                                                final ObjectProvider<Clock> clock) {
        String maxAge = environment.getProperty(SESSION_STATE + ".max-age");
        return new ProfileSessionState(query, callers, catalogue,
                maxAge == null ? ProfileSessionState.DEFAULT_MAX_AGE : Duration.parse(maxAge),
                failureGrace(environment), clock.getIfAvailable(Clock::systemUTC));
    }
}
