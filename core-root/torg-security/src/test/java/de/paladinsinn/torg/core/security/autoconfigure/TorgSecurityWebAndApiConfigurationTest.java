/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.api.UserProfileApiController;
import de.paladinsinn.torg.core.security.api.UserProfileApiExceptionHandler;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileApiKeyPagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesExceptionHandler;
import de.paladinsinn.torg.core.security.web.UserProfileViews;
import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Period;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** The opt-in registration of the shared profile pages and of the REST API of the user profiles (ADR-064). */
class TorgSecurityWebAndApiConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withUserConfiguration(Ports.class, TorgSecurityWebConfiguration.class, TorgSecurityApiConfiguration.class);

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
        UserTime userTime() {
            return new UserTime(request -> java.time.ZoneOffset.UTC, new TorgI18nProperties(), Clock.systemUTC());
        }
    }
}
