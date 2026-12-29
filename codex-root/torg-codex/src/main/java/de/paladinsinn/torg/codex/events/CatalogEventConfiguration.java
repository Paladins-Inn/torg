/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.drivethru.adapter.out.event.SpringDomainEventPublisherAdapter;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogRepeatPermissionPort;
import de.paladinsinn.torg.codex.application.service.CatalogRepeatService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Wires the published events of the factions and the cosms (ADR-003). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CatalogEventProperties.class)
public class CatalogEventConfiguration {
    @Bean
    CatalogCloudEventPublisher catalogCloudEventPublisher(final CatalogSnapshotQuery snapshots,
                                                          final CatalogEventProperties properties,
                                                          final ApplicationEventPublisher publisher) {
        return new CatalogCloudEventPublisher(snapshots, properties, publisher, Clock.systemUTC());
    }

    @Bean
    CatalogRepeatCommand catalogRepeatCommand(final CatalogSnapshotQuery snapshots,
                                              final CatalogRepeatPermissionPort permission,
                                              final ApplicationEventPublisher publisher) {
        return new CatalogRepeatService(snapshots, permission, new SpringDomainEventPublisherAdapter(publisher));
    }
}
