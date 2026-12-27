/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.security.domain.event.UserProfileLocked;
import de.paladinsinn.torg.core.security.keycloak.KeycloakAdminRoleAdapter;
import de.paladinsinn.torg.core.security.keycloak.UnconfiguredRoleAdapter;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.core.security.security.RoleGroupAuthorities;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Spring Security building blocks and the Keycloak adapter of the shared security function (ADR-064): the beans,
 * their configuration from the SSO properties, the fail-fast check, and that they back off for beans of the
 * application. All values are synthetic.
 */
class TorgSecuritySpringSecurityConfigurationTest {
    private static final String KEYS = "torg.encryption.keys.[syn-1]=" + Fixtures.KEY;
    private static final String CURRENT = "torg.encryption.current-key=syn-1";
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");

    private final UserProfileLogin login = mock(UserProfileLogin.class);

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(Collaborators.class, TorgSecuritySpringSecurityConfiguration.class)
                .withBean(UserProfileLogin.class, () -> login)
                .withPropertyValues(KEYS, CURRENT, "kp.sso.role-group-parent=syn-codex");
    }

    @Test
    void theBuildingBlocksAreWiredWithoutSso() {
        runner().run(context -> {
            assertThat(context).hasNotFailed()
                    .hasSingleBean(RoleGroupAuthorities.class)
                    .hasSingleBean(UserProfileLoginAuthoritiesMapper.class)
                    .hasSingleBean(BearerTokenProfileResolver.class)
                    .hasSingleBean(RoleGroupJwtAuthenticationConverter.class)
                    .hasSingleBean(ApiKeyAuthenticationFilterFactory.class)
                    .hasSingleBean(SecurityCallerFactory.class)
                    .hasBean(TorgSecuritySpringSecurityConfiguration.BEARER_TOKEN_TYPE_VALIDATOR)
                    .doesNotHaveBean(Filter.class);
            assertThat(context.getBean(IdentityProviderRolePort.class)).isInstanceOf(UnconfiguredRoleAdapter.class);
            assertThat(context.getBean(TorgSecurityStartupCheck.class).sso()).isFalse();
            assertThat(context.getBean(TorgSecurityKeycloakProperties.class).getTimeout()).hasSeconds(5);

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-API-Key", "codex_syn");
            context.getBean(ApiKeyAuthenticationFilterFactory.class).create().doFilter(request, response,
                    (req, res) -> { });
            assertThat(response.getHeader("WWW-Authenticate")).as("the realm defaults to torg")
                    .isEqualTo("ApiKey realm=\"torg\"");

            @SuppressWarnings("unchecked")
            OAuth2TokenValidator<Jwt> validator = context.getBean(
                    TorgSecuritySpringSecurityConfiguration.BEARER_TOKEN_TYPE_VALIDATOR, OAuth2TokenValidator.class);
            assertThat(validator.validate(Jwt.withTokenValue("t").header("alg", "none").claim("typ", "ID").build())
                    .hasErrors()).isTrue();
        });
    }

    @Test
    void theCheckOfTheSessionStateIsOptIn() {
        UserProfileQuery query = mock(UserProfileQuery.class);
        runner().withBean(UserProfileQuery.class, () -> query)
                .run(context -> assertThat(context).doesNotHaveBean(ProfileSessionState.class));
        runner().withBean(UserProfileQuery.class, () -> query)
                .withPropertyValues("torg.security.session-state.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(ProfileSessionState.class));
        runner().withBean(UserProfileQuery.class, () -> query)
                .withPropertyValues("torg.security.session-state.enabled=true",
                        "torg.security.session-state.max-age=PT30S")
                .run(context -> assertThat(context).hasSingleBean(ProfileSessionState.class));
    }

    @Test
    void aChangeOfAProfileForgetsItsStateAndTheGraceIsConfigurable() {
        UserProfileQuery query = mock(UserProfileQuery.class);
        LoginIdentity identity = new LoginIdentity("https://sso.example.invalid/realms/syn", "sub-syn", "syn", null,
                null, Set.of(Fixtures.ADMIN), null);
        runner().withBean(UserProfileQuery.class, () -> query)
                .withPropertyValues("torg.security.session-state.enabled=true",
                        "torg.security.session-state.failure-grace=PT0S")
                .run(context -> {
                    when(login.signInWithBearerToken(identity)).thenReturn(new SignedIn(PROFILE, Set.of(), true));
                    BearerTokenProfileResolver resolver = context.getBean(BearerTokenProfileResolver.class);
                    resolver.resolve(identity);
                    resolver.resolve(identity);
                    verify(login).signInWithBearerToken(identity);

                    context.publishEvent(new UserProfileLocked(PROFILE, null, Instant.EPOCH));
                    resolver.resolve(identity);
                    verify(login, times(2)).signInWithBearerToken(identity);
                });
    }

    @Test
    void theLoginMapperUsesTheGroupsTheUserNameClaimAndTheTimeZoneOfTheApplication() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.ADMIN), true));
        runner().withPropertyValues("kp.sso.groups-claim=syn-groups",
                        "spring.security.oauth2.client.provider.sso.user-name-attribute=syn_name")
                .withBean(LoginTimeZoneSource.class, () -> () -> Optional.of("Europe/Berlin"))
                .run(context -> {
                    OidcUserAuthority authority = new OidcUserAuthority(new OidcIdToken("t",
                            Instant.parse("2026-12-25T10:00:00Z"), Instant.parse("2026-12-25T11:00:00Z"),
                            Map.of("iss", "https://sso.example.invalid/realms/syn", "sub", "sub-syn",
                                    "syn_name", "syn-user", "syn-groups", List.of("/syn-codex/admin"))));

                    var result = context.getBean(UserProfileLoginAuthoritiesMapper.class)
                            .mapAuthorities(List.of(authority));

                    assertThat(result).extracting(GrantedAuthority::getAuthority).contains("ROLE_ADMIN");
                    verify(login).signIn(new LoginIdentity("https://sso.example.invalid/realms/syn", "sub-syn",
                            "syn-user", null, null, Set.of(Fixtures.ADMIN), "Europe/Berlin"));
                });
    }

    @Test
    void theApplicationNameIsTheRealmOfTheApiKeys() {
        runner().withPropertyValues("spring.application.name=torg-codex").run(context -> {
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-API-Key", "codex_syn");
            context.getBean(ApiKeyAuthenticationFilterFactory.class).create().doFilter(request, response,
                    (req, res) -> { });
            assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("ApiKey realm=\"torg-codex\"");
        });
    }

    @Test
    void aConfiguredSsoClientIsTheKeycloakAdminClient() {
        runner().withPropertyValues(
                        "spring.security.oauth2.client.registration.sso.client-id=syn-codex",
                        "spring.security.oauth2.client.registration.sso.client-secret=syn-secret",
                        "spring.security.oauth2.client.provider.sso.issuer-uri=https://sso.example.invalid/realms/syn",
                        "torg.security.keycloak.timeout=PT2S")
                .withBean(Clock.class, MovingClock::new)
                .run(context -> {
                    assertThat(context.getBean(IdentityProviderRolePort.class))
                            .isInstanceOf(KeycloakAdminRoleAdapter.class);
                    assertThat(context.getBean(TorgSecurityKeycloakProperties.class).getTimeout()).hasSeconds(2);
                });
    }

    @Test
    void theProfileSsoNeedsACompleteConfiguration() {
        runner().withPropertyValues("spring.profiles.active=sso",
                        "spring.security.oauth2.client.registration.sso.client-id=syn-codex")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .rootCause().isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("client-secret").hasMessageContaining("issuer-uri")
                        .hasMessageNotContaining("syn-codex"));
        runner().withPropertyValues("spring.profiles.active=sso",
                        "spring.security.oauth2.client.registration.sso.client-id=syn-codex",
                        "spring.security.oauth2.client.registration.sso.client-secret=syn-secret",
                        "spring.security.oauth2.client.provider.sso.issuer-uri=https://sso.example.invalid/realms/syn",
                        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://sso.example.invalid/realms/syn")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(TorgSecurityStartupCheck.class).sso()).isTrue();
                });
    }

    @Test
    void theApplicationReplacesTheBeans() {
        IdentityProviderRolePort roles = mock(IdentityProviderRolePort.class);
        SecurityCallerFactory callers = new SecurityCallerFactory(Fixtures.catalogue());
        runner().withBean(IdentityProviderRolePort.class, () -> roles)
                .withBean(SecurityCallerFactory.class, () -> callers)
                .run(context -> {
                    assertThat(context.getBean(IdentityProviderRolePort.class)).isSameAs(roles);
                    assertThat(context.getBean(SecurityCallerFactory.class)).isSameAs(callers);
                });
    }

    /** The beans of the rest of the auto-configuration that the building blocks need. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties({KpSsoProperties.class, TorgEncryptionProperties.class})
    static class Collaborators {
        @Bean
        RoleCatalogue roleCatalogue() {
            return Fixtures.catalogue();
        }

        @Bean
        RoleGroupMapping roleGroupMapping(final RoleCatalogue catalogue, final KpSsoProperties sso) {
            return new RoleGroupMapping(catalogue, sso.getRoleGroupParent());
        }

        @Bean
        ApiKeyLogin apiKeyLogin() {
            return presented -> Optional.empty();
        }

        @Bean
        ApiKeyRateLimiter apiKeyRateLimiter() {
            return new ApiKeyRateLimiter(new MovingClock());
        }
    }
}
