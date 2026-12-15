/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibraryCacheConfig;
import de.paladinsinn.drivethru.DriveThruLibraryCacheService;
import de.paladinsinn.drivethru.client.DriveThruProperties;
import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.security.LibrarySyncRun;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.api.observability.MicrometerLibrarySyncMetrics;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationQuery;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.GenericApplicationListener;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of the distributed library sync (ADR-023, amendment 2026-12-15) against a latched DriveThruRPG
 * stub: the worker never writes the session, so a gated publication stays censored until a request of the session
 * merged the published run state, and the reader's cancel censors it again at once (constitution, section V: actual
 * output differences between ownership states). A run whose heartbeats no longer arrive is interrupted after the
 * stale timeout and restarted by the next request of its session. The context runs with a 200 ms heartbeat and a
 * 2 s stale timeout.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest(properties = {SyncStateAwait.FAST_HEARTBEAT_PROPERTY, SyncStateAwait.SHORT_STALE_TIMEOUT_PROPERTY})
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class LibrarySyncEndToEndTest {

    private static final String CANCEL_KEY = "c0ffee00c0ffee00c0ffee00c0ffee00c0ffee00";
    private static final String STALE_KEY = "5ca1ab1e5ca1ab1e5ca1ab1e5ca1ab1e5ca1ab1e";
    private static final String AYSLE = "sourcebook-aysle";
    private static final String AYSLE_DETAIL = "/spells/drm-spell-aysle";
    private static final String CORE_LIST = "/spell-lists/drm-spell-list-core";
    private static final String OWNER_ONLY = "DRM-AYSLE-OWNER-ONLY";
    private static final String TEASER = "DRM-AYSLE-TEASER";
    private static final int HTTP_OK = 200;
    private static final int LATCH_TIMEOUT_SECONDS = 15;
    private static final String PAGE_ONE_AYSLE = "{\"links\":{\"next\":%s},"
            + "\"meta\":{\"itemsPerPage\":50,\"currentPage\":1},"
            + "\"data\":[{\"id\":\"1\",\"type\":\"OrderProduct\","
            + "\"attributes\":{\"productId\":284210,\"customerId\":424242,\"files\":[]}}]}";
    private static final String PAGE_TWO_LIVING_LAND = "{\"links\":{\"next\":null},"
            + "\"meta\":{\"itemsPerPage\":50,\"currentPage\":2},"
            + "\"data\":[{\"id\":\"2\",\"type\":\"OrderProduct\","
            + "\"attributes\":{\"productId\":247246,\"customerId\":424242,\"files\":[]}}]}";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DriveThruProperties driveThruProperties;

    @Autowired
    private LibrarySyncRegistry registry;

    @Autowired
    private MeterRegistry meters;

    @Autowired
    private UserNotificationQuery notificationQuery;

    @Autowired
    private DriveThruLibraryCacheService cacheService;

    @Autowired
    private CacheManager cacheManager;

    private final CountDownLatch pageOneRequested = new CountDownLatch(1);
    private final CountDownLatch releasePageOne = new CountDownLatch(1);
    private final CountDownLatch pageTwoRequested = new CountDownLatch(1);
    private final CountDownLatch releasePageTwo = new CountDownLatch(1);
    private String originalBaseUrl;
    private HttpServer latchServer;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws IOException {
        clearLibraryCache();
        originalBaseUrl = driveThruProperties.getBaseUrl();
        latchServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        latchServer.setExecutor(Executors.newCachedThreadPool());
        latchServer.start();
        driveThruProperties.setBaseUrl("http://127.0.0.1:" + latchServer.getAddress().getPort() + "/api/vBeta");
        latchServer.createContext("/api/vBeta/auth_key", exchange -> writeJson(exchange, "application/json",
                "{\"token\":\"e2e-sync-jwt\",\"refreshToken\":\"e2e-refresh\",\"refreshTokenTTL\":4102444800}"));
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @AfterEach
    void tearDown() {
        releasePageOne.countDown();
        releasePageTwo.countDown();
        driveThruProperties.setBaseUrl(originalBaseUrl);
        latchServer.stop(0);
        clearLibraryCache();
    }

    @Test
    void gatedPublicationIsCensoredUntilARequestMergedTheRunAndAgainAfterTheReaderCancelled() throws Exception {
        servePages(true);
        double activeBefore = activeWorkers();
        MockHttpSession session = signIn(CANCEL_KEY);
        UUID runId = SyncStateAwait.syncState(session).syncGenerationId();

        String lockedDetail = mockMvc.perform(get(AYSLE_DETAIL).session(session))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        String lockedList = page(session, CORE_LIST);
        assertThat(lockedDetail).contains("DRM-spell-Aysle").doesNotContain(OWNER_ONLY);
        assertThat(lockedList).contains(TEASER).doesNotContain(OWNER_ONLY);

        releasePageOne.countDown();
        assertThat(pageTwoRequested.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        SyncStateAwait.awaitCondition("a heartbeat with the Aysle sourcebook",
                () -> registry.find(runId).map(run -> run.ownedCodexIds().contains(AYSLE)).orElse(false));
        assertThat(SyncStateAwait.ownedCodexIds(session))
                .as("the worker never writes the session; only a request merges the run")
                .doesNotContain(AYSLE);

        String unlockedDetail = mockMvc.perform(get(AYSLE_DETAIL).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String unlockedList = page(session, CORE_LIST);
        assertThat(unlockedDetail).contains(OWNER_ONLY);
        assertThat(unlockedList).isNotEqualTo(lockedList).contains(OWNER_ONLY).doesNotContain(TEASER);
        assertThat(SyncStateAwait.syncState(session).status()).isEqualTo(SyncStatus.RUNNING);

        String cancelFragment = mockMvc.perform(post("/library/sync/cancel")
                        .session(session)
                        .header("HX-Request", "true")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(cancelFragment).contains("Cancelling Library Sync");
        assertThat(SyncStateAwait.ownedCodexIds(session)).as("every role is removed at once").isEmpty();
        assertThat(SyncStateAwait.syncState(session).status()).isEqualTo(SyncStatus.CANCELLED);

        String cancelledDetail = mockMvc.perform(get(AYSLE_DETAIL).session(session))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        String cancelledList = page(session, CORE_LIST);
        assertThat(cancelledDetail).doesNotContain(OWNER_ONLY);
        assertThat(cancelledList).isNotEqualTo(unlockedList).contains(TEASER).doesNotContain(OWNER_ONLY);
        SyncStateAwait.awaitCondition("the worker's cancel confirmation",
                () -> registry.find(runId).map(run -> run.status() == SyncStatus.CANCELLED).orElse(false));

        releasePageTwo.countDown();
        SyncStateAwait.awaitCondition("the cancelled worker to stop", () -> activeWorkers() <= activeBefore);
        assertThat(cacheService.findCachedLibrary(ApiKeyFingerprint.of(CANCEL_KEY)))
                .as("cancelled runs never fill the library cache")
                .isEmpty();
        assertThat(page(session, CORE_LIST)).contains(TEASER).doesNotContain(OWNER_ONLY);
        assertThat(titles(session)).contains("Library Sync Started", "Cancelling Library Sync",
                "Library Sync Cancelled");
    }

    @Test
    void syncActionsAreCsrfProtectedAndNeedADriveThruSession() throws Exception {
        mockMvc.perform(post("/library/sync/cancel")).andExpect(status().isForbidden());
        mockMvc.perform(post("/library/sync/resume")).andExpect(status().isForbidden());
        mockMvc.perform(post("/library/sync/cancel").header(HttpHeaders.ORIGIN, "https://evil.example").with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/library/sync/cancel").with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/library/sync/resume").header("HX-Request", "true").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(header().string("HX-Redirect", "/login"));

        servePages(false);
        releasePageOne.countDown();
        MockHttpSession session = signIn(CANCEL_KEY);
        SyncStateAwait.awaitSyncStatus(mockMvc, session, SyncStatus.COMPLETED);

        mockMvc.perform(post("/library/sync/cancel")
                        .session(session)
                        .header(HttpHeaders.REFERER, "http://localhost/spells")
                        .with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/spells"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "private, no-store"));
        assertThat(SyncStateAwait.syncState(session).status())
                .as("nothing runs, nothing is cancelled")
                .isEqualTo(SyncStatus.COMPLETED);
        assertThat(page(session, CORE_LIST)).contains(OWNER_ONLY);
        assertThat(mockMvc.perform(post("/library/sync/resume")
                        .session(session)
                        .header("HX-Request", "true")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).contains("Library Sync Complete");
        assertThat(titles(session)).doesNotContain("Cancelling Library Sync", "Library Sync Restarted");
    }

    @Test
    void runWithoutHeartbeatIsInterruptedAfterTheStaleTimeoutAndRestartedByTheNextRequest() throws Exception {
        servePages(false);
        double restartsBefore = restarts();
        double staleBefore = staleRuns();
        MockHttpSession session = signIn(STALE_KEY);
        UUID runId = SyncStateAwait.syncState(session).syncGenerationId();
        long silentEpoch = registry.find(runId).orElseThrow().epoch();
        HeartbeatLoss loss = new HeartbeatLoss(runId, silentEpoch);
        ConfigurableApplicationContext context = (ConfigurableApplicationContext) webApplicationContext;
        context.addApplicationListener(loss);
        try {
            SyncStateAwait.awaitCondition("the watchdog to interrupt the silent run",
                    () -> registry.find(runId).map(run -> run.status() == SyncStatus.INTERRUPTED).orElse(false));
            SyncStateAwait.awaitCondition("the stale run to be counted", () -> staleRuns() > staleBefore);
            assertThat(staleRuns()).isEqualTo(staleBefore + 1);
            assertThat(restarts()).isEqualTo(restartsBefore);

            mockMvc.perform(get("/").session(session)).andExpect(status().isOk());

            LibrarySyncRun restarted = registry.find(runId).orElseThrow();
            assertThat(restarted.status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(restarted.epoch()).isGreaterThan(silentEpoch);
            assertThat(SyncStateAwait.syncState(session).status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(SyncStateAwait.syncState(session).syncGenerationId()).isEqualTo(runId);
            assertThat(restarts()).isEqualTo(restartsBefore + 1);
            assertThat(titles(session)).contains("Library Sync Restarted");

            mockMvc.perform(get("/").session(session)).andExpect(status().isOk());
            assertThat(restarts()).as("one restart per interruption").isEqualTo(restartsBefore + 1);
        } finally {
            context.removeApplicationListener(loss);
            releasePageOne.countDown();
        }

        SyncStateAwait.awaitSyncStatus(mockMvc, session, SyncStatus.COMPLETED);
        assertThat(SyncStateAwait.ownedCodexIds(session)).contains(AYSLE);
        assertThat(mockMvc.perform(get(AYSLE_DETAIL).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).contains(OWNER_ONLY);
    }

    private MockHttpSession signIn(final String apiKey) throws Exception {
        MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/login")
                        .param("apiKey", apiKey)
                        .with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(pageOneRequested.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        assertThat(SyncStateAwait.syncState(session).status()).isEqualTo(SyncStatus.RUNNING);
        return session;
    }

    /** Page 1 (Aysle) waits for its latch; with a second page, page 2 (Living Land) waits for its own latch. */
    private void servePages(final boolean twoPages) {
        latchServer.createContext("/api/vBeta/order_products", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            try {
                if (query != null && query.contains("page=1")) {
                    pageOneRequested.countDown();
                    releasePageOne.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                    writeJson(exchange, "application/vnd.api+json", PAGE_ONE_AYSLE.formatted(twoPages
                            ? "\"/api/vBeta/order_products?page=2&pageSize=50\""
                            : "null"));
                } else {
                    pageTwoRequested.countDown();
                    releasePageTwo.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                    writeJson(exchange, "application/vnd.api+json", PAGE_TWO_LIVING_LAND);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                exchange.close();
            }
        });
    }

    private String page(final MockHttpSession session, final String path) throws Exception {
        return mockMvc.perform(get(path).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private List<String> titles(final MockHttpSession session) {
        String channelId = (String) session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR);
        return notificationQuery.pending(channelId).stream().map(UserNotification::title).toList();
    }

    private double activeWorkers() {
        return meters.get(MicrometerLibrarySyncMetrics.ACTIVE).gauge().value();
    }

    private double restarts() {
        return meters.get(MicrometerLibrarySyncMetrics.RESTARTED).counter().count();
    }

    private double staleRuns() {
        return meters.get(MicrometerLibrarySyncMetrics.ENDED).tag("reason", "stale").counter().count();
    }

    private void clearLibraryCache() {
        Cache libCache = cacheManager.getCache(DriveThruLibraryCacheConfig.LIBRARY_CACHE);
        if (libCache != null) {
            libCache.clear();
        }
    }

    private static void writeJson(final HttpExchange exchange, final String contentType, final String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(HTTP_OK, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    /**
     * Loses every state the silent epoch of a run sends (a dead replica or a broken link): the worker keeps loading,
     * but its heartbeats never reach the registry.
     */
    private static final class HeartbeatLoss implements GenericApplicationListener {

        private final UUID runId;
        private final long epoch;

        HeartbeatLoss(final UUID runId, final long epoch) {
            this.runId = runId;
            this.epoch = epoch;
        }

        @Override
        public boolean supportsEventType(final ResolvableType eventType) {
            return PayloadApplicationEvent.class.isAssignableFrom(eventType.toClass());
        }

        @Override
        public void onApplicationEvent(final ApplicationEvent event) {
            if (event instanceof PayloadApplicationEvent<?> payload
                    && payload.getPayload() instanceof LibrarySyncState state
                    && state.runId().equals(runId)
                    && state.epoch() == epoch) {
                throw new IllegalStateException("Heartbeat lost on its way to the registry.");
            }
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE;
        }
    }
}
