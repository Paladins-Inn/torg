/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.codex.messaging.LocalClusterEventPublisher;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.time.Clock;

/**
 * Wiring of the distributed library sync (ADR-023, amendment 2026-12-15): its timing, this replica's registry of the
 * runs and the in-process cluster event publisher used without the profile {@code messaging}.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LibrarySyncProperties.class)
public class LibrarySyncConfiguration {

    /**
     * This replica's copy of all library sync runs. Every change is raised as a local
     * {@link de.paladinsinn.security.LibrarySyncRunChanged} event.
     *
     * @param properties sync timing
     * @param publisher  Spring event publisher for the change signals
     * @return registry fed by the cluster events
     */
    @Bean
    public LibrarySyncRegistry librarySyncRegistry(final LibrarySyncProperties properties,
                                                   final ApplicationEventPublisher publisher) {
        return new LibrarySyncRegistry(properties.registryTtl(), Clock.systemUTC(), publisher::publishEvent);
    }

    /**
     * In-process cluster events for a single replica.
     *
     * @param publisher Spring event publisher
     * @return cluster event port delivering events as Spring events
     */
    @Bean
    @Profile("!messaging")
    public ClusterEventPort localClusterEventPublisher(final ApplicationEventPublisher publisher) {
        return new LocalClusterEventPublisher(publisher);
    }
}
