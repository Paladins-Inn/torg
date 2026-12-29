/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.i18n.consent.CookieSettingsPage;
import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.api.UserProfileApiController;
import de.paladinsinn.torg.core.security.api.UserProfileApiExceptionHandler;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileApiKeyPagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesExceptionHandler;
import de.paladinsinn.torg.core.security.web.UserProfileViews;
import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The opt-in registration of the shared profile pages and of the REST API of the user profiles (ADR-064). */
class TorgSecurityWebAndApiConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withUserConfiguration(Ports.class, TorgSecurityWebConfiguration.class, TorgSecurityApiConfiguration.class);

    @AfterEach
    void removeRequestAndSignIn() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void bothAreOffByDefault() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(UserProfilePagesController.class);
            assertThat(context).doesNotHaveBean(UserProfileApiController.class);
        });
    }

    @Test
    void thePagesAreRegisteredWithTheirSettings() {
        runner.withPropertyValues("torg.security.web.enabled=true", "torg.security.web.base-path=/profiles/",
                        "torg.security.web.layout-view=codex/userProfilePage", "torg.security.web.page-size=7",
                        "torg.security.web.login-path=/admin/oauth2/authorization/sso")
                .run(context -> {
                    assertThat(context).hasSingleBean(UserProfilePagesController.class)
                            .hasSingleBean(UserProfileApiKeyPagesController.class)
                            .hasSingleBean(UserProfilePagesExceptionHandler.class)
                            .hasSingleBean(UserProfileViews.class)
                            .doesNotHaveBean(UserProfileApiController.class);
                    assertThat(context.getBean(UserProfileWebSettings.class)).isEqualTo(new UserProfileWebSettings(
                            "/profiles", "codex/userProfilePage", "/admin/oauth2/authorization/sso", "X-API-Key",
                            "/link", 7));
                });
    }

    @Test
    void theViewSwitchOfTheListIsOptIn() {
        runner.withPropertyValues("torg.security.web.enabled=true")
                .run(context -> assertThat(context.getBean(UserProfileWebSettings.class).viewSwitch()).isFalse());
        runner.withPropertyValues("torg.security.web.enabled=true", "torg.security.web.view-switch.enabled=true")
                .run(context -> assertThat(context.getBean(UserProfileWebSettings.class).viewSwitch()).isTrue());
    }

    @Test
    void anApplicationSwitchesTheApiKeysOfThePagesOff() {
        runner.withPropertyValues("torg.security.web.enabled=true")
                .run(context -> assertThat(context.getBean(UserProfileWebSettings.class).apiKeys()).isTrue());
        runner.withPropertyValues("torg.security.web.enabled=true", "torg.security.web.api-keys.enabled=false")
                .run(context -> {
                    assertThat(context).hasSingleBean(UserProfilePagesController.class)
                            .doesNotHaveBean(UserProfileApiKeyPagesController.class);
                    assertThat(context.getBean(UserProfileWebSettings.class).apiKeys()).isFalse();
                });
    }

    @Test
    void anApplicationHidesTheNotificationChannelAndThePublicVisibility() {
        runner.withPropertyValues("torg.security.web.enabled=true").run(context -> {
            assertThat(context.getBean(UserProfileWebSettings.class).notificationChannel()).isTrue();
            assertThat(context.getBean(UserProfileWebSettings.class).publicVisibility()).isTrue();
        });
        runner.withPropertyValues("torg.security.web.enabled=true",
                "torg.security.web.notification-channel.enabled=false").run(context -> {
                    assertThat(context.getBean(UserProfileWebSettings.class).notificationChannel()).isFalse();
                    assertThat(context.getBean(UserProfileWebSettings.class).publicVisibility()).isTrue();
                });
        runner.withPropertyValues("torg.security.web.enabled=true",
                "torg.security.web.public-visibility.enabled=false").run(context -> {
                    assertThat(context.getBean(UserProfileWebSettings.class).notificationChannel()).isTrue();
                    assertThat(context.getBean(UserProfileWebSettings.class).publicVisibility()).isFalse();
                });
    }

    @Test
    void aSignedInUserHasTheTimeZoneOfTheOwnProfile() {
        runner.withPropertyValues("torg.security.web.enabled=true").run(context -> {
            UserTimeZoneProvider zone = context.getBean(UserTimeZoneProvider.class);
            assertThat(zone.timeZoneId(new MockHttpServletRequest())).isEmpty();

            SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(Jwt.withTokenValue("t")
                    .header("alg", "none").subject("syn").claim("iss", "https://issuer.test").build(), List.of(), "syn"));
            when(context.getBean(UserProfileQuery.class).findOwn(any()))
                    .thenReturn(Optional.of(UserProfile.builder().timeZone("Europe/Berlin").build()));
            assertThat(zone.timeZoneId(new MockHttpServletRequest())).contains("Europe/Berlin");
        });
    }

    @Test
    void theCookieSettingsOfAUserWithAProfileAreATabOfTheProfile() {
        runner.withPropertyValues("torg.security.web.enabled=true").run(context -> {
            CookieSettingsPage page = context.getBean(CookieSettingsPage.class);
            assertThat(page.url(new MockHttpServletRequest())).isEmpty();

            SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(Jwt.withTokenValue("t")
                    .header("alg", "none").subject("syn").claim("iss", "https://issuer.test").build(), List.of(), "syn"));
            UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
            when(context.getBean(UserProfileQuery.class).findOwn(any()))
                    .thenReturn(Optional.of(UserProfile.builder().id(id).build()));
            assertThat(page.url(new MockHttpServletRequest())).hasValueSatisfying(url ->
                    assertThat(url).endsWith("/" + id + "?tab=cookies"));
        });
    }

    @Test
    void aNewProfileGetsTheTimeZoneOfTheBrowser() {
        runner.withPropertyValues("torg.security.web.enabled=true").run(context -> {
            LoginTimeZoneSource zone = context.getBean(LoginTimeZoneSource.class);
            assertThat(zone.current()).as("outside a request").isEmpty();

            MockHttpServletRequest request = new MockHttpServletRequest();
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
            assertThat(zone.current()).as("without the cookie").isEmpty();
            request.setCookies(new Cookie("TORG_TZ", "Europe%2FBerlin"));
            assertThat(zone.current()).contains("Europe/Berlin");
        });
    }

    @Test
    void anApplicationReplacesTheTimeZones() {
        runner.withPropertyValues("torg.security.web.enabled=true")
                .withBean(LoginTimeZoneSource.class, () -> Optional::empty)
                .withBean(UserTimeZoneProvider.class, () -> request -> Optional.empty())
                .run(context -> assertThat(context).hasSingleBean(LoginTimeZoneSource.class)
                        .hasSingleBean(UserTimeZoneProvider.class));
    }

    @Test
    void theApiIsRegistered() {
        runner.withPropertyValues("torg.security.api.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(UserProfileApiController.class)
                            .hasSingleBean(UserProfileApiExceptionHandler.class)
                            .hasSingleBean(UserProfileApiMapper.class)
                            .doesNotHaveBean(UserProfilePagesController.class);
                    assertThat(context.getBean(TorgSecurityApiProperties.class).getBasePath())
                            .isEqualTo("/api/user-profile");
                });
    }

    @Test
    void neitherIsRegisteredOutsideAWebApplication() {
        new ApplicationContextRunner()
                .withUserConfiguration(Ports.class, TorgSecurityWebConfiguration.class,
                        TorgSecurityApiConfiguration.class)
                .withPropertyValues("torg.security.web.enabled=true", "torg.security.api.enabled=true")
                .run(context -> assertThat(context).doesNotHaveBean(UserProfilePagesController.class)
                        .doesNotHaveBean(UserProfileApiController.class));
    }

    /** The ports and policies that the main auto-configuration and torg-i18n provide. */
    @Configuration(proxyBeanMethods = false)
    static class Ports {
        @Bean
        UserProfileQuery query() {
            return mock(UserProfileQuery.class);
        }

        @Bean
        ProfileHistoryChangeQuery historyChanges() {
            return mock(ProfileHistoryChangeQuery.class);
        }

        @Bean
        UserProfileCommand command() {
            return mock(UserProfileCommand.class);
        }

        @Bean
        DiscordLink discord() {
            return mock(DiscordLink.class);
        }

        @Bean
        AccountLifecycle lifecycle() {
            return mock(AccountLifecycle.class);
        }

        @Bean
        ApiKeyQuery keyQuery() {
            return mock(ApiKeyQuery.class);
        }

        @Bean
        ApiKeyCommand keyCommand() {
            return mock(ApiKeyCommand.class);
        }

        @Bean
        ProfileAccess access() {
            return new ProfileAccess(Fixtures.policy());
        }

        @Bean
        UserProfilePolicy profilePolicy() {
            return new UserProfilePolicy(ProfileExtensions.NONE);
        }

        @Bean
        ApiKeyLifetime lifetime() {
            return new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of(Fixtures.ADMIN));
        }

        @Bean
        SecurityCallerFactory callers() {
            return new SecurityCallerFactory(Fixtures.catalogue());
        }

        @Bean
        TorgI18nProperties i18n() {
            return new TorgI18nProperties();
        }

        @Bean
        UserTime userTime() {
            return new UserTime(request -> java.time.ZoneOffset.UTC, new TorgI18nProperties(), Clock.systemUTC());
        }
    }
}
