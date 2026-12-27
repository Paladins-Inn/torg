/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.NotificationCommand;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsAutoConfiguration;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsProperties;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The switch {@code dcis.notifications.enabled} of the DCIS (ADR-055): the real {@code application.yaml} binds the
 * switch to {@code torg.notifications.require-channel}, so the start fails without a delivery channel. The test
 * wires the module {@code torg-notifications} and the configuration of the DCIS without the rest of the application.
 */
class DcisNotificationWiringTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class))
            .withUserConfiguration(DcisNotificationConfiguration.class, Ports.class)
            .withBean("messageSource", ResourceBundleMessageSource.class, ResourceBundleMessageSource::new);

    /** The ports the listener reads through; the persistence adapters are not part of this test. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgI18nProperties.class)
    static class Ports {
        @Bean
        ArbitrationPersistencePort arbitrations() {
            return Mockito.mock(ArbitrationPersistencePort.class);
        }

        @Bean
        UserProfilePersistencePort profiles() {
            return Mockito.mock(UserProfilePersistencePort.class);
        }

        @Bean
        DiscordLink discord() {
            return Mockito.mock(DiscordLink.class);
        }

        @Bean
        de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles() {
            return Mockito.mock(de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort.class);
        }
    }

    @Test
    void theSwitchIsOffByDefaultAndTheDcisStartsWithoutAChannel() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(DcisNotificationProperties.class).isEnabled()).isFalse();
            assertThat(context.getBean(DcisNotificationProperties.class).getTenant()).isEqualTo("dcis");
            assertThat(context.getBean(TorgNotificationsProperties.class).isRequireChannel()).isFalse();
            assertThat(context.getBeansOfType(ArbitrationNotificationListener.class)).isEmpty();
            assertThat(context.getBeansOfType(NotificationChannel.class)).isEmpty();
            assertThat(context.getBean(NotificationCommand.class)).isNotNull();
        });
    }

    @Test
    void anEnabledSwitchWithoutAChannelFailsTheStart() {
        runner.withPropertyValues("dcis.notifications.enabled=true").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("torg.notifications.require-channel")
                    .hasMessageContaining("torg.notifications.mail.enabled")
                    .hasMessageContaining("torg.notifications.discord.enabled");
        });
    }

    @Test
    void anEnabledSwitchWithAMailChannelStartsAndWiresTheListener() {
        runner.withPropertyValues("dcis.notifications.enabled=true", "torg.notifications.mail.enabled=true")
                .withBean(JavaMailSender.class, JavaMailSenderImpl::new)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(TorgNotificationsProperties.class).isRequireChannel()).isTrue();
                    assertThat(context.getBeansOfType(ArbitrationNotificationListener.class)).hasSize(1);
                    assertThat(context.getBeansOfType(NotificationChannel.class)).hasSize(1);
                });
    }

    @Test
    void anEnabledSwitchWithADiscordChannelStarts() {
        runner.withPropertyValues("dcis.notifications.enabled=true", "torg.notifications.discord.enabled=true",
                        "torg.notifications.discord.token=syn-token")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
