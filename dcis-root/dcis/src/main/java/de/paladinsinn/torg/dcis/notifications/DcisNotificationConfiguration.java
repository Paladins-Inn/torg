/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring of the notifications of the DCIS (ADR-055, ADR-060). The listener of the arbitrations and the resolver of the
 * contacts of the user profiles, which the central listener of {@code torg-notifications} needs, exist only with
 * {@code dcis.notifications.enabled=true}; without it the DCIS publishes no notification request, whatever the
 * module {@code torg-notifications} has in its context. With the switch, {@code application.yaml} also sets
 * {@code torg.notifications.require-channel}, so the start fails without a delivery channel.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DcisNotificationProperties.class)
public class DcisNotificationConfiguration {
    /**
     * @param arbitrations the persistence of the arbitrations.
     * @param profiles     the directory of the user profiles; it lists the admins.
     * @param publisher    the publisher of the Spring events.
     * @param properties   the configuration of the notifications.
     * @return the listener of the domain events of the arbitrations.
     */
    @Bean
    @ConditionalOnProperty(prefix = "dcis.notifications", name = "enabled", havingValue = "true")
    public ArbitrationNotificationListener arbitrationNotificationListener(
            final ArbitrationPersistencePort arbitrations, final UserProfilePersistencePort profiles,
            final ApplicationEventPublisher publisher, final DcisNotificationProperties properties) {
        return new ArbitrationNotificationListener(arbitrations, profiles, publisher, properties);
    }

    /**
     * The contacts of the shared user profiles; with it, {@code torg-notifications} wires its central listener of the
     * notifications to users (ADR-055).
     *
     * @param profiles the persistence of the shared user profiles of torg-security (ADR-064).
     * @return the resolver of the contacts.
     */
    @Bean
    @ConditionalOnProperty(prefix = "dcis.notifications", name = "enabled", havingValue = "true")
    public SharedProfileContacts sharedProfileContacts(
            final de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort profiles) {
        return new SharedProfileContacts(profiles);
    }
}
