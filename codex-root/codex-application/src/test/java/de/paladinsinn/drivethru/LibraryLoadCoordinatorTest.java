/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link LibraryLoadCoordinator}: cache fast paths, per-fingerprint serialization,
 * re-entrancy, lock cleanup, and independence of distinct fingerprints.
 */
class LibraryLoadCoordinatorTest {

    private static final long TIMEOUT_SECONDS = 10L;
    private static final int PRODUCT_ID = 910_001;
    private static final Instant LOADED_AT = Instant.parse("2026-12-12T10:15:30Z");
    private static final DriveThruLibrarySnapshot SNAPSHOT =
            new DriveThruLibrarySnapshot(List.of(PRODUCT_ID), "777001", LOADED_AT);

    private final DriveThruLibraryCacheService cacheService = mock(DriveThruLibraryCacheService.class);
    private final LibraryLoadCoordinator coordinator = new LibraryLoadCoordinator(cacheService);
    private final ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of("aabbccddeeff00112233445566778899aabbccdd");
    private final ApiKeyFingerprint otherFingerprint = ApiKeyFingerprint.of("1122334455667788990011223344556677889900");
    private final DrivethruToken token = new DrivethruToken();
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @AfterEach
    void shutdown() {
        executor.shutdownNow();
    }

    @Test
    void returnsCachedSnapshotsWithoutLocking() throws Exception {
        when(cacheService.findCachedLibrary(fingerprint)).thenReturn(Optional.of(SNAPSHOT));

        assertThat(coordinator.loadCoordinated(fingerprint, token)).isSameAs(SNAPSHOT);
        assertThat(coordinator.findCached(fingerprint)).contains(SNAPSHOT);
        verify(cacheService, never()).loadLibrary(any(), any());
        assertThat(coordinator.activeLockCount()).isZero();
    }

    @Test
    void returnsASnapshotCachedWhileWaitingForTheLock() throws Exception {
        when(cacheService.findCachedLibrary(fingerprint)).thenReturn(Optional.empty(), Optional.of(SNAPSHOT));

        assertThat(coordinator.loadCoordinated(fingerprint, token)).isSameAs(SNAPSHOT);
        verify(cacheService, never()).loadLibrary(any(), any());
        assertThat(coordinator.activeLockCount()).isZero();
    }

    @Test
    void loadsOnACacheMissAndReleasesTheLockEntry() throws Exception {
        when(cacheService.findCachedLibrary(fingerprint)).thenReturn(Optional.empty());
        when(cacheService.loadLibrary(fingerprint, token)).thenReturn(SNAPSHOT);

        assertThat(coordinator.loadCoordinated(fingerprint, token)).isSameAs(SNAPSHOT);
        assertThat(coordinator.activeLockCount()).isZero();
        assertThat(coordinator.findCached(fingerprint)).isEmpty();
    }

    @Test
    void reloadsThroughTheCacheServiceAndReleasesTheLockEvenWhenSuperseded() throws Exception {
        LibraryBatchListener listener = batch -> { };
        Runnable validator = () -> { };
        when(cacheService.reloadLibraryStreaming(fingerprint, token, listener, validator)).thenReturn(SNAPSHOT);
        when(cacheService.reloadLibraryStreaming(eq(otherFingerprint), same(token), same(listener), any()))
                .thenThrow(new SupersededSyncException("logout"));

        assertThat(coordinator.reloadCoordinated(fingerprint, token, listener, validator)).isSameAs(SNAPSHOT);
        assertThatThrownBy(() -> coordinator.reloadCoordinated(otherFingerprint, token, listener, null))
                .isInstanceOf(SupersededSyncException.class);
        assertThat(coordinator.activeLockCount()).isZero();
    }

    @Test
    void rejectsMissingArguments() {
        LibraryBatchListener listener = batch -> { };

        assertThatThrownBy(() -> coordinator.loadCoordinated(null, token)).hasMessage("fingerprint");
        assertThatThrownBy(() -> coordinator.loadCoordinated(fingerprint, null)).hasMessage("token");
        assertThatThrownBy(() -> coordinator.reloadCoordinated(null, token, listener, null)).hasMessage("fingerprint");
        assertThatThrownBy(() -> coordinator.reloadCoordinated(fingerprint, null, listener, null)).hasMessage("token");
        assertThatThrownBy(() -> coordinator.reloadCoordinated(fingerprint, token, null, null)).hasMessage("listener");
    }

    @Test
    void nestedCallsOnTheSameThreadAreReentrantAndKeepTheEntryUntilTheOutermostCallCompletes() throws Exception {
        AtomicInteger locksDuringNestedReload = new AtomicInteger(-1);
        when(cacheService.findCachedLibrary(fingerprint)).thenReturn(Optional.empty());
        when(cacheService.reloadLibraryStreaming(same(fingerprint), same(token), any(), any())).thenReturn(SNAPSHOT);
        when(cacheService.loadLibrary(fingerprint, token)).thenAnswer(invocation -> {
            coordinator.reloadCoordinated(fingerprint, token, batch -> { }, null);
            locksDuringNestedReload.set(coordinator.activeLockCount());
            return SNAPSHOT;
        });

        assertThat(coordinator.loadCoordinated(fingerprint, token)).isSameAs(SNAPSHOT);

        assertThat(locksDuringNestedReload).hasValue(1);
        assertThat(coordinator.activeLockCount()).isZero();
    }

    @Test
    void concurrentLoadsOfTheSameFingerprintHitUpstreamOnlyOnce() throws Exception {
        AtomicReference<DriveThruLibrarySnapshot> cache = new AtomicReference<>();
        CountDownLatch firstLoadStarted = new CountDownLatch(1);
        CountDownLatch releaseFirstLoad = new CountDownLatch(1);
        AtomicInteger upstreamLoads = new AtomicInteger();
        when(cacheService.findCachedLibrary(fingerprint)).thenAnswer(invocation -> Optional.ofNullable(cache.get()));
        when(cacheService.loadLibrary(fingerprint, token)).thenAnswer(invocation -> {
            upstreamLoads.incrementAndGet();
            firstLoadStarted.countDown();
            assertThat(releaseFirstLoad.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            cache.set(SNAPSHOT);
            return SNAPSHOT;
        });

        Future<DriveThruLibrarySnapshot> first = executor.submit(() -> coordinator.loadCoordinated(fingerprint, token));
        assertThat(firstLoadStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        Future<DriveThruLibrarySnapshot> second = executor.submit(() -> coordinator.loadCoordinated(fingerprint, token));
        releaseFirstLoad.countDown();

        assertThat(first.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isSameAs(SNAPSHOT);
        assertThat(second.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isSameAs(SNAPSHOT);
        assertThat(upstreamLoads).hasValue(1);
        assertThat(coordinator.activeLockCount()).isZero();
    }

    @Test
    void distinctFingerprintsDoNotBlockEachOther() throws Exception {
        CountDownLatch firstLoadStarted = new CountDownLatch(1);
        CountDownLatch releaseFirstLoad = new CountDownLatch(1);
        when(cacheService.findCachedLibrary(any())).thenReturn(Optional.empty());
        when(cacheService.loadLibrary(fingerprint, token)).thenAnswer(invocation -> {
            firstLoadStarted.countDown();
            assertThat(releaseFirstLoad.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            return SNAPSHOT;
        });
        when(cacheService.loadLibrary(otherFingerprint, token)).thenReturn(SNAPSHOT);

        Future<DriveThruLibrarySnapshot> blocked = executor.submit(() -> coordinator.loadCoordinated(fingerprint, token));
        assertThat(firstLoadStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        try {
            DriveThruLibrarySnapshot other = CompletableFuture
                    .supplyAsync(() -> loadUnchecked(otherFingerprint), executor)
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertThat(other).isSameAs(SNAPSHOT);
            assertThat(coordinator.activeLockCount()).isEqualTo(1);
        } finally {
            releaseFirstLoad.countDown();
        }
        assertThat(blocked.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isSameAs(SNAPSHOT);
        assertThat(coordinator.activeLockCount()).isZero();
    }

    private DriveThruLibrarySnapshot loadUnchecked(final ApiKeyFingerprint key) {
        try {
            return coordinator.loadCoordinated(key, token);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
