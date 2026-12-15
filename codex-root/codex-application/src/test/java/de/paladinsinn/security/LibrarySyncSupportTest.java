/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Collaborators of the library sync (ADR-023, amendment 2026-12-15): the required ones are checked, meters and clock
 * have defaults, and the default meters record nothing.
 */
class LibrarySyncSupportTest {

    private final ClusterEventPort clusterEvents = event -> { };
    private final LibrarySyncProperties properties = LibrarySyncProperties.defaults();
    private final LibrarySyncRegistry registry = new LibrarySyncRegistry(properties.registryTtl(), Clock.systemUTC());
    private final TaskScheduler scheduler = mock(TaskScheduler.class);

    @Test
    void requiredCollaboratorsAreChecked() {
        LibrarySyncMetrics metrics = LibrarySyncMetrics.NONE;
        assertThatThrownBy(() -> new LibrarySyncSupport(null, registry, properties, scheduler, metrics, null))
                .hasMessage("clusterEvents");
        assertThatThrownBy(() -> new LibrarySyncSupport(clusterEvents, null, properties, scheduler, metrics, null))
                .hasMessage("registry");
        assertThatThrownBy(() -> new LibrarySyncSupport(clusterEvents, registry, null, scheduler, metrics, null))
                .hasMessage("properties");
        assertThatThrownBy(() -> new LibrarySyncSupport(clusterEvents, registry, properties, null, metrics, null))
                .hasMessage("scheduler");
    }

    @Test
    void metersAndClockHaveDefaults() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);
        LibrarySyncMetrics metrics = mock(LibrarySyncMetrics.class);

        LibrarySyncSupport defaults = new LibrarySyncSupport(clusterEvents, registry, properties, scheduler, null,
                null);
        LibrarySyncSupport explicit = new LibrarySyncSupport(clusterEvents, registry, properties, scheduler, metrics,
                fixed);

        assertThat(defaults.metrics()).isSameAs(LibrarySyncMetrics.NONE);
        assertThat(defaults.clock().getZone()).isEqualTo(ZoneOffset.UTC);
        assertThat(explicit.metrics()).isSameAs(metrics);
        assertThat(explicit.clock()).isSameAs(fixed);
        assertThat(explicit.clusterEvents()).isSameAs(clusterEvents);
        assertThat(explicit.registry()).isSameAs(registry);
        assertThat(explicit.properties()).isSameAs(properties);
        assertThat(explicit.scheduler()).isSameAs(scheduler);
    }

    @Test
    void defaultMetersRecordNothing() {
        LibrarySyncMetrics none = LibrarySyncMetrics.NONE;

        assertThatCode(() -> {
            none.workerStarted();
            none.workerStopped();
            none.ended(LibrarySyncMetrics.SUCCESS);
            none.restarted();
        }).doesNotThrowAnyException();
    }
}
