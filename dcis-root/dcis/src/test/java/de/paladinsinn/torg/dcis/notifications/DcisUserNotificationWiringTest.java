/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsAutoConfiguration;
import de.paladinsinn.torg.core.notifications.service.UserNotificationListener;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With {@code dcis.notifications.enabled=true}, the DCIS provides the contacts of its shared user profiles, and
 * {@code torg-notifications} wires its central listener of the notifications to users (ADR-055).
 */
class DcisUserNotificationWiringTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class))
            .withUserConfiguration(DcisNotificationConfiguration.class, Ports.class)
            .withBean("messageSource", ResourceBundleMessageSource.class, ResourceBundleMessageSource::new);

    /** The ports of the listeners; the persistence adapters are not part of this test. */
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
        de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles() {
            return Mockito.mock(de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort.class);
        }
    }

    @Test
    void theSwitchWiresTheContactsAndTheCentralListener() {
        runner.withPropertyValues("dcis.notifications.enabled=true").run(context -> {
            assertThat(context).hasSingleBean(SharedProfileContacts.class);
            assertThat(context).hasSingleBean(UserNotificationListener.class);
        });
    }

    @Test
    void withoutTheSwitchThereIsNoCentralListener() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(SharedProfileContacts.class);
            assertThat(context).doesNotHaveBean(UserNotificationListener.class);
        });
    }
}
