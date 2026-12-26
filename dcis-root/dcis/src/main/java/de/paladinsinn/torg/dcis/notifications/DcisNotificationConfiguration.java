/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring of the notifications of the DCIS (ADR-055, ADR-060). The listener exists only with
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
     * @param profiles     the directory of the user profiles.
     * @param discord      the Discord link of the shared user profiles (ADR-064).
     * @param publisher    the publisher of the Spring events.
     * @param properties   the configuration of the notifications.
     * @param i18n         the languages of the application; the default language is the language of the messages.
     * @return the listener of the domain events of the arbitrations.
     */
    @Bean
    @ConditionalOnProperty(prefix = "dcis.notifications", name = "enabled", havingValue = "true")
    public ArbitrationNotificationListener arbitrationNotificationListener(
            final ArbitrationPersistencePort arbitrations, final UserProfilePersistencePort profiles,
            final DiscordLink discord, final ApplicationEventPublisher publisher,
            final DcisNotificationProperties properties, final TorgI18nProperties i18n) {
        return new ArbitrationNotificationListener(arbitrations, profiles, discord, publisher, properties,
                i18n.getDefaultLocale());
    }
}
