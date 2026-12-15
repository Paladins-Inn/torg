/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncMetrics;
import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.security.LibrarySyncRun;
import de.paladinsinn.security.LibrarySyncSupport;
import de.paladinsinn.security.LibrarySyncWatchdog;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.api.observability.MicrometerLibrarySyncMetrics;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.TaskScheduler;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Wiring of the distributed library sync runtime (ADR-023, amendment 2026-12-15): sync meters only with a meter
 * registry, the synchronizer's collaborators, and the watchdog scheduled every heartbeat interval.
 */
class LibrarySyncRuntimeConfigurationTest {

    private static final Duration HEARTBEAT = Duration.ofSeconds(7);
    private static final LibrarySyncProperties PROPERTIES =
            new LibrarySyncProperties(HEARTBEAT, null, null, null, "pod-config");
    private static final long EPOCH = 42L;

    private final LibrarySyncRuntimeConfiguration configuration = new LibrarySyncRuntimeConfiguration();
    private final List<ClusterEvent> published = new ArrayList<>();
    private final ClusterEventPort clusterEvents = published::add;
    private final TaskScheduler scheduler = mock(TaskScheduler.class);

    @Test
    void metersAreRecordedOnlyWithAMeterRegistry() {
        MeterRegistry meterRegistry = new SimpleMeterRegistry();

        LibrarySyncMetrics without = configuration.librarySyncMetrics(provider(null), PROPERTIES);
        LibrarySyncMetrics with = configuration.librarySyncMetrics(provider(meterRegistry), PROPERTIES);

        assertThat(without).isSameAs(LibrarySyncMetrics.NONE);
        assertThat(with).isInstanceOf(MicrometerLibrarySyncMetrics.class);
        assertThat(meterRegistry.find(MicrometerLibrarySyncMetrics.ACTIVE).gauge()).isNotNull();
    }

    @Test
    void supportBundlesTheCollaboratorsWithTheSystemClock() {
        LibrarySyncRegistry registry = new LibrarySyncRegistry(PROPERTIES.registryTtl(), java.time.Clock.systemUTC());
        LibrarySyncMetrics metrics = mock(LibrarySyncMetrics.class);

        LibrarySyncSupport support = configuration.librarySyncSupport(clusterEvents, registry, PROPERTIES, scheduler,
                metrics);

        assertThat(support.clusterEvents()).isSameAs(clusterEvents);
        assertThat(support.registry()).isSameAs(registry);
        assertThat(support.properties()).isSameAs(PROPERTIES);
        assertThat(support.scheduler()).isSameAs(scheduler);
        assertThat(support.metrics()).isSameAs(metrics);
        assertThat(support.clock().getZone()).isEqualTo(ZoneOffset.UTC);
    }

    @Test
    void watchdogChecksEveryHeartbeatInterval() {
        LibrarySyncRegistry registry = mock(LibrarySyncRegistry.class);
        UUID runId = UUID.randomUUID();
        LibrarySyncRun silent = new LibrarySyncRun(runId, ApiKeyFingerprint.of("watchdog-key"), "channel", "pod-a",
                EPOCH, SyncStatus.RUNNING, List.of(), null, Instant.EPOCH, 1L);
        when(registry.stale(PROPERTIES.staleTimeout())).thenReturn(List.of(silent));
        LibrarySyncSupport support = configuration.librarySyncSupport(clusterEvents, registry, PROPERTIES, scheduler,
                LibrarySyncMetrics.NONE);
        Instant before = Instant.now();

        LibrarySyncWatchdog watchdog = configuration.librarySyncWatchdog(support);

        assertThat(watchdog).isNotNull();
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        ArgumentCaptor<Instant> firstRun = ArgumentCaptor.forClass(Instant.class);
        verify(scheduler).scheduleAtFixedRate(task.capture(), firstRun.capture(), eq(HEARTBEAT));
        assertThat(firstRun.getValue()).isAfterOrEqualTo(before.plus(HEARTBEAT));
        task.getValue().run();
        assertThat(published).singleElement().isInstanceOfSatisfying(LibrarySyncInterrupted.class, interrupted -> {
            assertThat(interrupted.runId()).isEqualTo(runId);
            assertThat(interrupted.epoch()).isEqualTo(EPOCH);
            assertThat(interrupted.detectedBy()).isEqualTo("pod-config");
        });
        verify(registry).stale(any());
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<MeterRegistry> provider(final MeterRegistry meterRegistry) {
        ObjectProvider<MeterRegistry> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(meterRegistry);
        return provider;
    }
}
