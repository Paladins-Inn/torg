/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring of the notifications of the Torg Codex to users by Discord direct message and email (ADR-055). The listener
 * of the library sync and the contacts of the user profiles, with which {@code torg-notifications} wires its central
 * listener, exist only with {@code torg.codex.user-notifications.enabled=true}. With the switch,
 * {@code application.yaml} also sets {@code torg.notifications.require-channel}, so the start fails without a delivery
 * channel.
 *
 * @author klenkes74
 * @since 3.2.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CodexUserNotificationProperties.class)
@ConditionalOnProperty(prefix = "torg.codex.user-notifications", name = "enabled", havingValue = "true")
public class CodexUserNotificationConfiguration {
    /**
     * @param publisher  the publisher of the Spring events.
     * @param properties the configuration of the notifications.
     * @return the listener of the failed library syncs of the user profiles.
     */
    @Bean
    public LibrarySyncUserNotifications librarySyncUserNotifications(final ApplicationEventPublisher publisher,
                                                                     final CodexUserNotificationProperties properties) {
        return new LibrarySyncUserNotifications(publisher, properties);
    }

    /**
     * @param profiles the persistence of the shared user profiles of torg-security (ADR-064).
     * @return the contacts of the user profiles.
     */
    @Bean
    public CodexProfileContacts codexProfileContacts(final UserProfilePersistencePort profiles) {
        return new CodexProfileContacts(profiles);
    }
}
