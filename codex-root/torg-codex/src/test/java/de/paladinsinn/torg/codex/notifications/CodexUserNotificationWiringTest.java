/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsAutoConfiguration;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsProperties;
import de.paladinsinn.torg.core.notifications.service.UserNotificationListener;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The switch {@code torg.codex.user-notifications.enabled} of the Torg Codex (ADR-055): off by default, so the Torg
 * Codex starts without a delivery channel; on, it wires the listener of the library sync, the contacts of the user
 * profiles, and the central listener of {@code torg-notifications}, and it requires a delivery channel.
 */
class CodexUserNotificationWiringTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class))
            .withUserConfiguration(CodexUserNotificationConfiguration.class, Ports.class)
            .withBean("messageSource", ResourceBundleMessageSource.class, ResourceBundleMessageSource::new);

    /** The persistence of the shared user profiles; the adapter is not part of this test. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgI18nProperties.class)
    static class Ports {
        @Bean
        UserProfilePersistencePort sharedProfiles() {
            return Mockito.mock(UserProfilePersistencePort.class);
        }
    }

    @Test
    void theSwitchIsOffByDefault() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(TorgNotificationsProperties.class).isRequireChannel()).isFalse();
            assertThat(context).doesNotHaveBean(LibrarySyncUserNotifications.class);
            assertThat(context).doesNotHaveBean(CodexProfileContacts.class);
            assertThat(context).doesNotHaveBean(UserNotificationListener.class);
        });
    }

    @Test
    void anEnabledSwitchWithoutAChannelFailsTheStart() {
        runner.withPropertyValues("torg.codex.user-notifications.enabled=true")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void anEnabledSwitchWithAMailChannelWiresTheListeners() {
        runner.withPropertyValues("torg.codex.user-notifications.enabled=true", "torg.notifications.mail.enabled=true")
                .withBean(JavaMailSender.class, JavaMailSenderImpl::new)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(TorgNotificationsProperties.class).isRequireChannel()).isTrue();
                    assertThat(context).hasSingleBean(LibrarySyncUserNotifications.class);
                    assertThat(context).hasSingleBean(CodexProfileContacts.class);
                    assertThat(context).hasSingleBean(UserNotificationListener.class);
                    assertThat(context.getBean(CodexUserNotificationProperties.class).getTenant()).isEqualTo("codex");
                });
    }
}
