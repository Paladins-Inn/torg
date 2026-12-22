/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link LibrarySyncWatchdog} (ADR-023): every run without heartbeat or cancel
 * confirmation within the stale timeout is announced as interrupted to every replica, and a failing check never
 * stops the schedule.
 */
class LibrarySyncWatchdogTest {

    private static final ApiKeyFingerprint KEY = ApiKeyFingerprint.of("watchdog-key");
    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");
    private static final String REPLICA = "pod-watchdog";
    private static final LibrarySyncProperties PROPERTIES =
            new LibrarySyncProperties(Duration.ofSeconds(10), null, null, null, REPLICA);
    private static final Duration HALF_STALE = PROPERTIES.staleTimeout().dividedBy(2);
    private static final long FIRST_EPOCH = 100L;
    private static final long SECOND_EPOCH = 200L;
    private static final long FRESH_EPOCH = 300L;

    private final LibrarySyncRegistryTest.MutableClock clock = new LibrarySyncRegistryTest.MutableClock(START);
    private final List<ClusterEvent> published = new ArrayList<>();
    private final ClusterEventPort clusterEvents = published::add;
    private LibrarySyncRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new LibrarySyncRegistry(PROPERTIES.registryTtl(), clock);
    }

    @Test
    void constructorRequiresEveryCollaborator() {
        assertThatThrownBy(() -> new LibrarySyncWatchdog(null, clusterEvents, PROPERTIES, clock))
                .hasMessage("registry is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncWatchdog(registry, null, PROPERTIES, clock))
                .hasMessage("clusterEvents is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncWatchdog(registry, clusterEvents, null, clock))
                .hasMessage("properties is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncWatchdog(registry, clusterEvents, PROPERTIES, null))
                .hasMessage("clock is marked non-null but is null");
    }

    @Test
    void everyStaleRunIsAnnouncedOnceWithItsEpoch() {
        UUID silent = running(FIRST_EPOCH);
        UUID cancelling = running(SECOND_EPOCH);
        registry.apply(new LibrarySyncCancelRequested(cancelling, KEY, START));
        clock.advance(HALF_STALE.multipliedBy(2).plusSeconds(1));
        UUID fresh = running(FRESH_EPOCH);
        LibrarySyncWatchdog watchdog = new LibrarySyncWatchdog(registry, clusterEvents, PROPERTIES, clock);

        watchdog.check();

        assertThat(published).containsExactlyInAnyOrder(
                new LibrarySyncInterrupted(silent, FIRST_EPOCH, REPLICA, clock.instant()),
                new LibrarySyncInterrupted(cancelling, SECOND_EPOCH, REPLICA, clock.instant()));
        assertThat(published).noneMatch(event -> ((LibrarySyncInterrupted) event).runId().equals(fresh));
    }

    @Test
    void nothingIsAnnouncedWithinTheStaleTimeout() {
        running(FIRST_EPOCH);
        clock.advance(HALF_STALE);

        new LibrarySyncWatchdog(registry, clusterEvents, PROPERTIES, clock).check();

        assertThat(published).isEmpty();
    }

    @Test
    void aFailingCheckNeverStopsTheSchedule() {
        running(FIRST_EPOCH);
        clock.advance(PROPERTIES.staleTimeout().plusSeconds(1));
        ClusterEventPort broken = event -> {
            throw new IllegalStateException("broker unavailable");
        };
        LibrarySyncRegistry failingRegistry = mock(LibrarySyncRegistry.class);
        when(failingRegistry.stale(any())).thenThrow(new IllegalStateException("registry broken"));

        assertThatCode(() -> new LibrarySyncWatchdog(registry, broken, PROPERTIES, clock).check())
                .doesNotThrowAnyException();
        assertThatCode(() -> new LibrarySyncWatchdog(failingRegistry, clusterEvents, PROPERTIES, clock).check())
                .doesNotThrowAnyException();
        assertThat(published).isEmpty();
    }

    private UUID running(final long epoch) {
        UUID runId = UUID.randomUUID();
        registry.apply(new LibrarySyncState(runId, KEY, "channel", "pod-a", epoch, SyncStatus.RUNNING, List.of(),
                null, clock.instant()));
        return runId;
    }
}
