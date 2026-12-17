/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.torg.codex.SharedRedisContainer;
import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.session.Session;
import org.springframework.session.data.redis.RedisSessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Regression test for the end of an SSE toast stream with the Redis session store (profile {@code redis},
 * ADR-024, ADR-027): the stream outlives the session, either because the reader signs out or because the session
 * and the stream expire together. When the emitter then ends, the container re-dispatches the request
 * ({@code DispatcherType.ASYNC}). Spring Session must not save the stale session of the initial dispatch again,
 * which failed with {@code IllegalStateException: Session was invalidated} and recorded the stream as
 * {@code uri="/error"}, {@code status="500"} in {@code http.server.requests}.
 */
@ActiveProfiles("redis")
@Import({TestcontainersConfiguration.class, NotificationStreamSessionEndIT.RedisContainerConfiguration.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "torg.codex.notifications.sse-timeout=3s")
class NotificationStreamSessionEndIT {

    private static final String METRIC = "http.server.requests";
    private static final Duration STREAM_END = Duration.ofSeconds(30);

    /** Initial dispatches of the stream that have left every filter, including the Spring Session filter. */
    private static final AtomicInteger FINISHED_INITIAL_DISPATCHES = new AtomicInteger();

    @TestConfiguration(proxyBeanMethods = false)
    static class RedisContainerConfiguration {

        /** The shared Redis of the test JVM; the context must not stop it (database 0). */
        @Bean(destroyMethod = "")
        @ServiceConnection(name = "redis")
        GenericContainer<?> redisContainer() {
            return SharedRedisContainer.started();
        }

        /**
         * Outermost filter of the initial dispatch: the session ends in production long after the initial dispatch
         * saved it, so the test ends the session only after this filter has returned.
         */
        @Bean
        FilterRegistrationBean<Filter> initialDispatchProbe() {
            FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>((request, response, chain) -> {
                try {
                    chain.doFilter(request, response);
                } finally {
                    FINISHED_INITIAL_DISPATCHES.incrementAndGet();
                }
            });
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
            registration.setDispatcherTypes(DispatcherType.REQUEST);
            registration.addUrlPatterns(WebNotificationSupport.CODEX_STREAM_ENDPOINT);
            return registration;
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private RedisSessionRepository sessions;

    @Autowired
    private SseNotificationBroadcaster broadcaster;

    @Autowired
    private MeterRegistry meterRegistry;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void streamClosedAfterSignOutEndsWithoutServerError() {
        String channelId = UUID.randomUUID().toString();
        String sessionId = storedSession(channelId);
        long recordedBefore = recordedRequests();
        int dispatchesBefore = FINISHED_INITIAL_DISPATCHES.get();

        CompletableFuture<HttpResponse<String>> stream = openStream(sessionId);
        awaitOpenStream(channelId, dispatchesBefore);
        sessions.deleteById(sessionId);
        broadcaster.closeChannel(channelId);

        assertStreamEndedCleanly(stream, recordedBefore);
    }

    @Test
    void streamTimedOutAfterSessionExpiryEndsWithoutServerError() {
        String channelId = UUID.randomUUID().toString();
        String sessionId = storedSession(channelId);
        long recordedBefore = recordedRequests();
        int dispatchesBefore = FINISHED_INITIAL_DISPATCHES.get();

        CompletableFuture<HttpResponse<String>> stream = openStream(sessionId);
        awaitOpenStream(channelId, dispatchesBefore);
        sessions.deleteById(sessionId);

        assertStreamEndedCleanly(stream, recordedBefore);
        assertThat(broadcaster.activeEmitterCount(channelId)).isZero();
    }

    private String storedSession(final String channelId) {
        var created = sessions.createSession();
        Session session = created;
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, channelId);
        sessions.save(created);
        return session.getId();
    }

    private CompletableFuture<HttpResponse<String>> openStream(final String sessionId) {
        String cookie = Base64.getEncoder().encodeToString(sessionId.getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + WebNotificationSupport.CODEX_STREAM_ENDPOINT))
                .header("Accept", "text/event-stream")
                .header("Cookie", "SESSION=" + cookie)
                .GET()
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
    }

    private void awaitOpenStream(final String channelId, final int dispatchesBefore) {
        await().atMost(STREAM_END).until(() -> FINISHED_INITIAL_DISPATCHES.get() > dispatchesBefore);
        assertThat(broadcaster.activeEmitterCount(channelId)).isEqualTo(1);
    }

    private void assertStreamEndedCleanly(final CompletableFuture<HttpResponse<String>> stream,
                                          final long recordedBefore) {
        HttpResponse<String> response = await().atMost(STREAM_END).until(() -> stream.getNow(null), r -> r != null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains(":connected");

        await().atMost(STREAM_END).until(() -> recordedRequests() > recordedBefore);
        List<Timer> timers = List.copyOf(meterRegistry.find(METRIC).timers());
        assertThat(timers)
                .as("no request of the stream ends as server error")
                .noneMatch(timer -> "500".equals(timer.getId().getTag("status"))
                        || "/error".equals(timer.getId().getTag("uri")));
        assertThat(timers)
                .as("the stream is recorded under its own route with status 200")
                .anyMatch(timer -> WebNotificationSupport.CODEX_STREAM_ENDPOINT.equals(timer.getId().getTag("uri"))
                        && "200".equals(timer.getId().getTag("status")) && timer.count() > 0);
    }

    private long recordedRequests() {
        return meterRegistry.find(METRIC).timers().stream().mapToLong(Timer::count).sum();
    }
}
