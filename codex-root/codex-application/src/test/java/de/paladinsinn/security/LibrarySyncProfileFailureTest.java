/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibrarySnapshot;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.TaskScheduler;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A failed background library sync of a user profile publishes {@link LibrarySyncFailedForProfile} (ADR-023, ADR-055);
 * a run without a profile and a completed run publish none.
 */
class LibrarySyncProfileFailureTest {
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("syn-api-key");
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final UUID PROFILE = UUID.randomUUID();

    private final DriveThruRPGService driveThru = mock(DriveThruRPGService.class);
    private final List<Object> events = new ArrayList<>();
    private final UUID runId = UUID.randomUUID();
    private LibrarySyncSupport support;

    @BeforeEach
    void setUp() {
        LibrarySyncRegistryTest.MutableClock clock = new LibrarySyncRegistryTest.MutableClock(NOW);
        LibrarySyncProperties properties = new LibrarySyncProperties(Duration.ofSeconds(10), null, null, null, "pod-a");
        TaskScheduler scheduler = mock(TaskScheduler.class);
        doReturn(mock(ScheduledFuture.class)).when(scheduler)
                .scheduleAtFixedRate(any(Runnable.class), any(Instant.class), any(Duration.class));
        ClusterEventPort port = event -> { };
        support = new LibrarySyncSupport(port, new LibrarySyncRegistry(properties.registryTtl(), clock), properties,
                scheduler, mock(LibrarySyncMetrics.class), clock);
    }

    private DriveThruLibrarySynchronizer synchronizer(final TaskExecutor executor) {
        return new DriveThruLibrarySynchronizer(driveThru, mock(CatalogReferenceQuery.class), executor, events::add,
                ObservationRegistry.NOOP, support);
    }

    private List<LibrarySyncFailedForProfile> failures() {
        return events.stream().filter(LibrarySyncFailedForProfile.class::isInstance)
                .map(LibrarySyncFailedForProfile.class::cast).toList();
    }

    @Test
    void aFailedRunOfAProfileTellsTheProfile() throws NoValidTokenException {
        when(driveThru.streamOwnedProductBatches(any(), any())).thenThrow(new IllegalStateException("syn"));

        synchronizer(new SyncTaskExecutor()).startRun(runId, null, FINGERPRINT, token(null), PROFILE);

        assertThat(failures()).containsExactly(new LibrarySyncFailedForProfile(PROFILE, runId, false));
    }

    @Test
    void anEndedDriveThruSessionTellsTheProfileToSignInAgain() throws NoValidTokenException {
        when(driveThru.streamOwnedProductBatches(any(), any())).thenThrow(new NoValidTokenException());

        synchronizer(new SyncTaskExecutor()).startRun(runId, "syn-channel", FINGERPRINT, token(null), PROFILE);

        assertThat(failures()).containsExactly(new LibrarySyncFailedForProfile(PROFILE, runId, true));
    }

    @Test
    void aRejectedRunOfAProfileTellsTheProfile() {
        synchronizer(task -> {
            throw new TaskRejectedException("syn");
        }).startRun(runId, null, FINGERPRINT, token(null), PROFILE);

        assertThat(failures()).containsExactly(new LibrarySyncFailedForProfile(PROFILE, runId, false));
    }

    @Test
    void aRunWithoutProfileAndACompletedRunTellNoProfile() throws NoValidTokenException {
        when(driveThru.streamOwnedProductBatches(any(), any())).thenThrow(new IllegalStateException("syn"));
        synchronizer(new SyncTaskExecutor()).startRun(runId, null, FINGERPRINT, token(null));
        assertThat(failures()).isEmpty();

        doReturn(DriveThruLibrarySnapshot.of(List.of(), null, NOW)).when(driveThru)
                .streamOwnedProductBatches(any(), any());
        synchronizer(new SyncTaskExecutor()).startRun(UUID.randomUUID(), null, FINGERPRINT, token(null), PROFILE);
        assertThat(failures()).isEmpty();
    }

    @Test
    void aRestartOnAnotherReplicaStillTellsTheProfile() throws NoValidTokenException {
        LibrarySyncRegistryTest.MutableClock clock = new LibrarySyncRegistryTest.MutableClock(NOW);
        LibrarySyncProperties properties = new LibrarySyncProperties(Duration.ofSeconds(10), null, null, null, "pod-b");
        TaskScheduler scheduler = mock(TaskScheduler.class);
        doReturn(mock(ScheduledFuture.class)).when(scheduler)
                .scheduleAtFixedRate(any(Runnable.class), any(Instant.class), any(Duration.class));
        List<Object> published = new ArrayList<>();
        LibrarySyncRegistry registry = new LibrarySyncRegistry(properties.registryTtl(), clock);
        // The state that the worker on pod-a sent before it went silent names the profile.
        registry.apply(new LibrarySyncState(runId, FINGERPRINT, null, "pod-a", 1L, SyncStatus.RUNNING, List.of(),
                null, NOW, PROFILE));
        LibrarySyncSupport restarting = new LibrarySyncSupport(published::add, registry, properties, scheduler,
                mock(LibrarySyncMetrics.class), clock);
        when(driveThru.streamOwnedProductBatches(any(), any())).thenThrow(new IllegalStateException("syn"));

        assertThat(new DriveThruLibrarySynchronizer(driveThru, mock(CatalogReferenceQuery.class),
                new SyncTaskExecutor(), events::add, ObservationRegistry.NOOP, restarting)
                .restartRun(runId, null, FINGERPRINT, token(null))).isTrue();

        assertThat(failures()).containsExactly(new LibrarySyncFailedForProfile(PROFILE, runId, false));
        assertThat(published).isNotEmpty().allSatisfy(event ->
                assertThat(((LibrarySyncState) event).profileId()).isEqualTo(PROFILE));
    }

    @Test
    void aFailureWithoutPublisherTellsNobody() throws NoValidTokenException {
        when(driveThru.streamOwnedProductBatches(any(), any())).thenThrow(new IllegalStateException("syn"));

        new DriveThruLibrarySynchronizer(driveThru, mock(CatalogReferenceQuery.class), new SyncTaskExecutor(), null,
                ObservationRegistry.NOOP, support).startRun(runId, null, FINGERPRINT, token(null), PROFILE);

        assertThat(events).isEmpty();
    }

    @Test
    void theEventNamesTheProfileAndTheRun() {
        assertThatThrownBy(() -> new LibrarySyncFailedForProfile(null, runId, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LibrarySyncFailedForProfile(PROFILE, null, false))
                .isInstanceOf(NullPointerException.class);
    }
}
