/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wiring of the distributed library sync (ADR-023): its timing and this replica's registry of the runs. The cluster
 * event port comes from {@link de.paladinsinn.torg.codex.messaging.ClusterEventConfiguration}.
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
}
