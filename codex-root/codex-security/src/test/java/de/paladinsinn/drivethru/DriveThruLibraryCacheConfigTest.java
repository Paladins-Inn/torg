/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import com.github.benmanes.caffeine.cache.Policy;
import com.github.benmanes.caffeine.cache.Ticker;
import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.interceptor.KeyGenerator;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DriveThruLibraryCacheConfig}: bounded expiring library cache registration,
 * defaults for invalid settings, and the fingerprint-only cache key generator.
 */
class DriveThruLibraryCacheConfigTest {

    private static final long DEFAULT_TTL_HOURS = 12L;
    private static final long DEFAULT_MAX_SIZE = 1_000L;
    private static final long CUSTOM_MAX_SIZE = 5L;
    private static final Duration CUSTOM_TTL = Duration.ofMinutes(30);
    private static final String SAMPLE_KEY = "aabbccddeeff00112233445566778899aabbccdd";

    private final DriveThruLibraryCacheConfig config = new DriveThruLibraryCacheConfig();

    @Test
    void defaultsToATwelveHourTtlAndThousandEntries() {
        DriveThruLibraryCacheConfig.DriveThruLibraryCacheProperties properties =
                new DriveThruLibraryCacheConfig.DriveThruLibraryCacheProperties();

        assertThat(properties.getTtl()).isEqualTo(Duration.ofHours(DEFAULT_TTL_HOURS));
        assertThat(properties.getMaxSize()).isEqualTo(DEFAULT_MAX_SIZE);
    }

    @Test
    void customizerRegistersTheConfiguredLibraryCacheWithoutTouchingOtherCaches() {
        FakeTicker ticker = new FakeTicker();
        CaffeineCacheManager manager = new CaffeineCacheManager();

        config.driveThruLibraryCacheCustomizer(properties(CUSTOM_TTL, CUSTOM_MAX_SIZE), tickerProvider(ticker))
                .customize(manager);

        Policy<Object, Object> policy = libraryPolicy(manager);
        assertThat(policy.expireAfterWrite().orElseThrow().getExpiresAfter()).isEqualTo(CUSTOM_TTL);
        assertThat(policy.eviction().orElseThrow().getMaximum()).isEqualTo(CUSTOM_MAX_SIZE);
        assertThat(nativeCache(manager, "drivethru.product").policy().expireAfterWrite()).isEmpty();

        CaffeineCache library = (CaffeineCache) manager.getCache(DriveThruLibraryCacheConfig.LIBRARY_CACHE);
        library.put("fingerprint", "snapshot");
        ticker.advance(CUSTOM_TTL.minusSeconds(1));
        assertThat(library.get("fingerprint", String.class)).isEqualTo("snapshot");
        ticker.advance(Duration.ofSeconds(1));
        assertThat(library.get("fingerprint", String.class)).isNull();
    }

    @Test
    void fallbackManagerReplacesMissingOrNegativeTtlsAndNonPositiveSizesWithSafeDefaults() {
        CaffeineCacheManager withoutTtl = config.fallbackCaffeineCacheManager(properties(null, 0L), tickerProvider(null));
        CaffeineCacheManager negativeTtl = config.fallbackCaffeineCacheManager(
                properties(Duration.ofSeconds(-1), -1L), tickerProvider(null));

        for (CaffeineCacheManager manager : List.of(withoutTtl, negativeTtl)) {
            Policy<Object, Object> policy = libraryPolicy(manager);
            assertThat(policy.expireAfterWrite().orElseThrow().getExpiresAfter())
                    .isEqualTo(Duration.ofHours(DEFAULT_TTL_HOURS));
            assertThat(policy.eviction().orElseThrow().getMaximum()).isEqualTo(1L);
        }
    }

    @Test
    void libraryCacheRecordsStatisticsForCacheMetrics() {
        CaffeineCacheManager customized = new CaffeineCacheManager();
        config.driveThruLibraryCacheCustomizer(properties(CUSTOM_TTL, CUSTOM_MAX_SIZE), tickerProvider(null))
                .customize(customized);
        CaffeineCacheManager fallback = config.fallbackCaffeineCacheManager(
                properties(CUSTOM_TTL, CUSTOM_MAX_SIZE), tickerProvider(null));

        for (CaffeineCacheManager manager : List.of(customized, fallback)) {
            com.github.benmanes.caffeine.cache.Cache<Object, Object> library =
                    nativeCache(manager, DriveThruLibraryCacheConfig.LIBRARY_CACHE);
            assertThat(library.policy().isRecordingStats()).isTrue();

            library.getIfPresent("missing");
            assertThat(library.stats().missCount()).isEqualTo(1L);
        }
    }

    @Test
    void fallbackManagerAcceptsAZeroTtl() {
        CaffeineCacheManager manager = config.fallbackCaffeineCacheManager(
                properties(Duration.ZERO, CUSTOM_MAX_SIZE), tickerProvider(new FakeTicker()));

        assertThat(libraryPolicy(manager).expireAfterWrite().orElseThrow().getExpiresAfter()).isEqualTo(Duration.ZERO);
    }

    @Test
    void keyGeneratorUsesOnlyTheFingerprintDigest() throws Exception {
        KeyGenerator generator = config.libraryCacheKeyGenerator();
        Method method = loadLibraryMethod();
        ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(SAMPLE_KEY);

        assertThat(generator.generate(new Object(), method, fingerprint, new DrivethruToken()))
                .isEqualTo(fingerprint.value())
                .asString().doesNotContain(SAMPLE_KEY);
    }

    @Test
    void keyGeneratorRejectsMethodsWithoutLeadingFingerprint() throws Exception {
        KeyGenerator generator = config.libraryCacheKeyGenerator();
        Method method = loadLibraryMethod();

        assertThatThrownBy(() -> generator.generate(new Object(), method))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("loadLibrary");
        assertThatThrownBy(() -> generator.generate(new Object(), method, SAMPLE_KEY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining(SAMPLE_KEY);
    }

    private static Method loadLibraryMethod() throws NoSuchMethodException {
        return DriveThruLibraryCacheService.class.getMethod("loadLibrary", ApiKeyFingerprint.class, DrivethruToken.class);
    }

    private static DriveThruLibraryCacheConfig.DriveThruLibraryCacheProperties properties(
            final Duration ttl, final long maxSize) {
        DriveThruLibraryCacheConfig.DriveThruLibraryCacheProperties properties =
                new DriveThruLibraryCacheConfig.DriveThruLibraryCacheProperties();
        properties.setTtl(ttl);
        properties.setMaxSize(maxSize);
        return properties;
    }

    private static ObjectProvider<Ticker> tickerProvider(final Ticker ticker) {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        if (ticker != null) {
            beanFactory.registerSingleton("ticker", ticker);
        }
        return beanFactory.getBeanProvider(Ticker.class);
    }

    private static Policy<Object, Object> libraryPolicy(final CaffeineCacheManager manager) {
        return nativeCache(manager, DriveThruLibraryCacheConfig.LIBRARY_CACHE).policy();
    }

    private static com.github.benmanes.caffeine.cache.Cache<Object, Object> nativeCache(
            final CaffeineCacheManager manager, final String name) {
        return ((CaffeineCache) manager.getCache(name)).getNativeCache();
    }

    /**
     * Manually advanced Caffeine ticker for deterministic expiry checks.
     */
    private static final class FakeTicker implements Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void advance(final Duration duration) {
            nanos.addAndGet(TimeUnit.NANOSECONDS.convert(duration));
        }
    }
}
