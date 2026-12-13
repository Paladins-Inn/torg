/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.drivethru.client.DriveThruRPGClient;
import de.paladinsinn.drivethru.token.DrivethruToken;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;

import java.util.ArrayList;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ADVENTURE_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.APPLICATION_KEY;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.CORE_RULES_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.CUSTOMER_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.SOURCEBOOK_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Wires the complete DriveThruRPG integration through {@link EnableDrivethruRPG} against WireMock
 * (ADR-012) and verifies the fingerprint-keyed library cache semantics of the Spring proxies (ADR-023).
 */
@WireMockTest
class DriveThruRPGConfigurationTest {

    private static final String LIBRARY_PATH = "/api/vBeta/order_products";
    private static final int PAGES = 2;

    private ApplicationContextRunner runner;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wireMock) {
        runner = new ApplicationContextRunner()
                .withUserConfiguration(DriveThruTestApplication.class)
                .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
                .withPropertyValues(
                        "drivethru.base-url=" + wireMock.getHttpBaseUrl() + DriveThruWireMockFixtures.API_BASE_PATH);
    }

    @Test
    void enableAnnotationRegistersTheIntegrationBeans() {
        runner.run(context -> {
            assertThat(context).hasNotFailed()
                    .hasSingleBean(DriveThruRPGConfiguration.class)
                    .hasSingleBean(DriveThruRPGClient.class)
                    .hasSingleBean(DriveThruRPGService.class)
                    .hasSingleBean(DriveThruLibraryCacheService.class)
                    .hasSingleBean(LibraryLoadCoordinator.class)
                    .hasSingleBean(CacheManager.class)
                    .hasBean("libraryCacheKeyGenerator");
            assertThat(context.getBean(CacheManager.class).getCache(DriveThruLibraryCacheConfig.LIBRARY_CACHE)).isNotNull();
        });
    }

    @Test
    void cachesTheTokenFreeLibrarySnapshotUnderTheFingerprint() {
        runner.run(context -> {
            DriveThruRPGService upstream = context.getBean(DriveThruRPGService.class);
            LibraryLoadCoordinator coordinator = context.getBean(LibraryLoadCoordinator.class);
            ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(APPLICATION_KEY);
            DrivethruToken token = upstream.getToken(APPLICATION_KEY).sessionCopy();

            assertThat(coordinator.findCached(fingerprint)).isEmpty();
            DriveThruLibrarySnapshot loaded = coordinator.loadCoordinated(fingerprint, token);
            DriveThruLibrarySnapshot cached = coordinator.loadCoordinated(fingerprint, token);

            assertThat(loaded.productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID, ADVENTURE_ID);
            assertThat(loaded.customerId()).isEqualTo(CUSTOMER_ID);
            assertThat(cached).isEqualTo(loaded);
            assertThat(coordinator.findCached(fingerprint)).contains(loaded);
            verify(PAGES, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
        });
    }

    @Test
    void streamingReloadCommitsOnlyRunsThatAreStillCurrent() {
        runner.run(context -> {
            DriveThruRPGService upstream = context.getBean(DriveThruRPGService.class);
            DriveThruLibraryCacheService cacheService = context.getBean(DriveThruLibraryCacheService.class);
            ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(APPLICATION_KEY);
            DrivethruToken token = upstream.getToken(APPLICATION_KEY).sessionCopy();

            assertThatThrownBy(() -> cacheService.reloadLibraryStreaming(fingerprint, token, batch -> { }, () -> {
                throw new SupersededSyncException("logout");
            })).isInstanceOf(SupersededSyncException.class);
            assertThat(cacheService.findCachedLibrary(fingerprint)).isEmpty();

            List<DriveThruLibraryBatch> batches = new ArrayList<>();
            DriveThruLibrarySnapshot reloaded = cacheService.reloadLibraryStreaming(fingerprint, token, batches::add);

            assertThat(batches).hasSize(PAGES);
            assertThat(cacheService.findCachedLibrary(fingerprint)).contains(reloaded);
        });
    }

    /**
     * Minimal host application enabling the DriveThruRPG integration with annotation-driven caching.
     * Deliberately not annotated with {@code @Configuration} so the integration's component scan
     * does not pick it up a second time.
     */
    @EnableDrivethruRPG
    @EnableCaching
    static class DriveThruTestApplication {
    }
}
