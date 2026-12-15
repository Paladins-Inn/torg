/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.security.LibrarySyncMetrics;
import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.security.LibrarySyncSupport;
import de.paladinsinn.security.LibrarySyncWatchdog;
import de.paladinsinn.torg.codex.api.observability.MicrometerLibrarySyncMetrics;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;

import java.time.Clock;

/**
 * Runtime of the distributed library sync (ADR-023, amendment 2026-12-15): the collaborators of the worker, the
 * sync meters and the watchdog, which every replica runs every heartbeat interval.
 */
@Configuration(proxyBeanMethods = false)
public class LibrarySyncRuntimeConfiguration {

    /**
     * Sync meters; without a meter registry nothing is recorded.
     *
     * @param meterRegistry optional meter registry
     * @param properties    replica id
     * @return sync meters
     */
    @Bean
    public LibrarySyncMetrics librarySyncMetrics(final ObjectProvider<MeterRegistry> meterRegistry,
                                                 final LibrarySyncProperties properties) {
        MeterRegistry registry = meterRegistry.getIfAvailable();
        return registry == null
                ? LibrarySyncMetrics.NONE
                : new MicrometerLibrarySyncMetrics(registry, properties.replicaId());
    }

    /**
     * Collaborators of the synchronizer.
     *
     * @param clusterEvents cluster event port (in-process or over the broker)
     * @param registry      this replica's copy of the runs
     * @param properties    sync timing
     * @param scheduler     heartbeat scheduler
     * @param metrics       sync meters
     * @return the collaborators
     */
    @Bean
    public LibrarySyncSupport librarySyncSupport(final ClusterEventPort clusterEvents,
                                                 final LibrarySyncRegistry registry,
                                                 final LibrarySyncProperties properties,
                                                 @Qualifier("drivethruSyncScheduler") final TaskScheduler scheduler,
                                                 final LibrarySyncMetrics metrics) {
        return new LibrarySyncSupport(clusterEvents, registry, properties, scheduler, metrics, Clock.systemUTC());
    }

    /**
     * The watchdog, scheduled every heartbeat interval.
     *
     * @param support collaborators of the sync
     * @return the scheduled watchdog
     */
    @Bean
    public LibrarySyncWatchdog librarySyncWatchdog(final LibrarySyncSupport support) {
        LibrarySyncWatchdog watchdog = new LibrarySyncWatchdog(support.registry(), support.clusterEvents(),
                support.properties(), support.clock());
        support.scheduler().scheduleAtFixedRate(watchdog::check,
                support.clock().instant().plus(support.properties().heartbeatInterval()),
                support.properties().heartbeatInterval());
        return watchdog;
    }
}
