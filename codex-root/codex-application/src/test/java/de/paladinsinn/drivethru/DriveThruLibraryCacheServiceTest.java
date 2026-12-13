/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the plain (non-proxied) behaviour of {@link DriveThruLibraryCacheService}; the
 * annotation-driven cache semantics are covered by {@link DriveThruRPGConfigurationTest}.
 */
class DriveThruLibraryCacheServiceTest {

    private static final int PRODUCT_ID = 910_001;
    private static final Instant LOADED_AT = Instant.parse("2026-12-12T10:15:30Z");
    private static final DriveThruLibrarySnapshot SNAPSHOT =
            new DriveThruLibrarySnapshot(List.of(PRODUCT_ID), "777001", LOADED_AT);
    private static final DriveThruLibraryBatch BATCH = new DriveThruLibraryBatch(1, List.of(PRODUCT_ID), "777001");

    private final DriveThruRPGService upstream = mock(DriveThruRPGService.class);
    private final CacheManager cacheManager = new ConcurrentMapCacheManager(DriveThruLibraryCacheConfig.LIBRARY_CACHE);
    private final DriveThruLibraryCacheService service = new DriveThruLibraryCacheService(upstream, cacheManager);
    private final ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of("aabbccddeeff00112233445566778899aabbccdd");
    private final DrivethruToken token = new DrivethruToken();

    @Test
    void loadLibraryStreamsTheCompleteLibraryWithANoOpListener() throws Exception {
        when(upstream.streamOwnedProductBatches(same(token), any())).thenAnswer(invocation -> {
            invocation.<LibraryBatchListener>getArgument(1).onBatch(BATCH);
            return SNAPSHOT;
        });

        assertThat(service.loadLibrary(fingerprint, token)).isSameAs(SNAPSHOT);
    }

    @Test
    void loadLibraryRequiresFingerprintAndToken() {
        assertThatThrownBy(() -> service.loadLibrary(null, token)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.loadLibrary(fingerprint, null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(upstream);
    }

    @Test
    void reloadForwardsEveryBatchToTheListener() throws Exception {
        List<DriveThruLibraryBatch> received = new ArrayList<>();
        when(upstream.streamOwnedProductBatches(same(token), any())).thenAnswer(invocation -> {
            invocation.<LibraryBatchListener>getArgument(1).onBatch(BATCH);
            return SNAPSHOT;
        });

        assertThat(service.reloadLibraryStreaming(fingerprint, token, received::add)).isSameAs(SNAPSHOT);
        assertThat(received).containsExactly(BATCH);
    }

    @Test
    void reloadRunsThePreCommitValidatorAfterStreaming() throws Exception {
        AtomicBoolean streamed = new AtomicBoolean();
        AtomicBoolean validatedAfterStreaming = new AtomicBoolean();
        when(upstream.streamOwnedProductBatches(same(token), any())).thenAnswer(invocation -> {
            streamed.set(true);
            return SNAPSHOT;
        });

        assertThat(service.reloadLibraryStreaming(fingerprint, token, batch -> { },
                () -> validatedAfterStreaming.set(streamed.get()))).isSameAs(SNAPSHOT);
        assertThat(validatedAfterStreaming).isTrue();
    }

    @Test
    void reloadPropagatesSupersessionFromThePreCommitValidator() throws Exception {
        when(upstream.streamOwnedProductBatches(same(token), any())).thenReturn(SNAPSHOT);

        assertThatThrownBy(() -> service.reloadLibraryStreaming(fingerprint, token, batch -> { }, () -> {
            throw new SupersededSyncException("logout");
        })).isInstanceOf(SupersededSyncException.class);
    }

    @Test
    void reloadRequiresFingerprintTokenAndListener() {
        LibraryBatchListener listener = batch -> { };

        assertThatThrownBy(() -> service.reloadLibraryStreaming(null, token, listener, null))
                .isInstanceOf(NullPointerException.class).hasMessage("fingerprint");
        assertThatThrownBy(() -> service.reloadLibraryStreaming(fingerprint, null, listener, null))
                .isInstanceOf(NullPointerException.class).hasMessage("token");
        assertThatThrownBy(() -> service.reloadLibraryStreaming(fingerprint, token, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("listener");
        verifyNoInteractions(upstream);
    }

    @Test
    void findCachedLibraryReadsTheFingerprintDigestEntry() {
        assertThat(service.findCachedLibrary(fingerprint)).isEmpty();

        cacheManager.getCache(DriveThruLibraryCacheConfig.LIBRARY_CACHE).put(fingerprint.value(), SNAPSHOT);

        assertThat(service.findCachedLibrary(fingerprint)).contains(SNAPSHOT);
        assertThat(service.findCachedLibrary(null)).isEmpty();
    }

    @Test
    void findCachedLibraryIsEmptyWhenTheCacheIsNotConfigured() {
        CacheManager withoutLibraryCache = mock(CacheManager.class);
        DriveThruLibraryCacheService unconfigured = new DriveThruLibraryCacheService(upstream, withoutLibraryCache);

        assertThat(unconfigured.findCachedLibrary(fingerprint)).isEmpty();
    }
}
