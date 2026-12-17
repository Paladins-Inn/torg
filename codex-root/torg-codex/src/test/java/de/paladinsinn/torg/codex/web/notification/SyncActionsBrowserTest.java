/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import gg.jte.Content;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.webjars.WebJarVersionLocator;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real headless-browser test of the library sync actions in {@code /js/notifications.js}
 * ({@code postSyncAction}, {@code resumeIfInterrupted}, the {@code [data-sync-cancel]} click branch;
 * ADR-023 and ADR-024). The page, the SSE stream and the sync endpoints are served by a
 * local stub server so the states can be driven deterministically; the real layout and the real sync
 * fragment templates are rendered.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class SyncActionsBrowserTest {

    private static final int HTTP_OK = 200;
    private static final int HTTP_NO_CONTENT = 204;
    /** Resolves the classpath location of a WebJar asset for the WebJar version on the classpath. */
    private static final WebJarVersionLocator WEBJARS = new WebJarVersionLocator();
    private static final int TIMEOUT_SECONDS = 10;
    private static final long POLL_PARK_NANOS = Duration.ofMillis(25).toNanos();
    private static final long QUIET_PERIOD_NANOS = Duration.ofMillis(400).toNanos();
    private static final String EXPECTED_CSRF = "sync-actions-csrf-token-value";

    @Autowired
    private TemplateEngine templateEngine;

    @Autowired
    private ToastViewModelMapper toastMapper;

    private HttpServer server;
    private Process chromeProcess;
    private Path profileDir;

    private final List<String> resumeRequests = new CopyOnWriteArrayList<>();
    private final List<String> cancelRequests = new CopyOnWriteArrayList<>();
    private final List<OutputStream> openSseStreams = new CopyOnWriteArrayList<>();
    private final CountDownLatch streamConnected = new CountDownLatch(1);
    private final AtomicInteger markerSeq = new AtomicInteger();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        profileDir = Files.createTempDirectory("torg-codex-chrome-sync-test-");
    }

    @AfterEach
    void tearDown() throws IOException {
        if (chromeProcess != null) {
            chromeProcess.destroyForcibly();
        }
        if (server != null) {
            server.stop(0);
        }
        if (profileDir != null && Files.exists(profileDir)) {
            try (var paths = Files.walk(profileDir)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                        // Best-effort temp cleanup.
                    }
                });
            }
        }
    }

    @Test
    void cancelButtonPostsOnceWithCsrfAndHtmxHeaderDisablesButtonAndShowsReturnedToast() throws Exception {
        String chrome = findChromeBinary();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium required for browser DOM test");
        UUID toastId = UUID.randomUUID();
        String toastHtml = renderToastFragment(List.of(toastMapper.toViewModel(new UserNotification(
                toastId, NotificationSeverity.INFO, "Library sync cancelled", "Stopped on request",
                Instant.now(), null))));
        startServer(toastHtml);

        try (CdpSession cdp = launchHeadlessChrome(chrome, baseUrl() + "/page?state=running")) {
            // notifications.js opens the stream on DOMContentLoaded, so its click handler is registered by then.
            assertThat(streamConnected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            awaitJsTrue(cdp, "document.querySelector('[data-sync-cancel]') !== null");

            cdp.evalString("document.querySelector('[data-sync-cancel]').click(); 'clicked'");

            awaitJsTrue(cdp, "document.querySelector('#codex-toast-container [data-notification-id=\"" + toastId
                    + "\"]') !== null");
            assertThat(cancelRequests).containsExactly(EXPECTED_CSRF + "|true");
            assertThat(resumeRequests).isEmpty();
            assertThat(cdp.evalString("document.querySelector('[data-sync-cancel]').disabled")).isEqualTo("true");
        }
    }

    @Test
    void interruptedStateSendsExactlyOneResumePerInterruption() throws Exception {
        String chrome = findChromeBinary();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium required for browser DOM test");
        startServer("");

        try (CdpSession cdp = launchHeadlessChrome(chrome, baseUrl() + "/page?state=interrupted")) {
            assertThat(streamConnected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            // 1. The interrupted state rendered with the page triggers exactly one resume (DOMContentLoaded).
            awaitCount(resumeRequests, 1);
            assertThat(resumeRequests).containsExactly(EXPECTED_CSRF + "|true");

            // 2. A second interrupted render without a non-interrupted state in between sends nothing.
            pushStatus(cdp, SyncIndicator.INTERRUPTED);
            quietPeriod();
            assertThat(resumeRequests).hasSize(1);

            // 3. After a non-interrupted state a new interruption sends one request again.
            pushStatus(cdp, SyncIndicator.RUNNING);
            quietPeriod();
            assertThat(resumeRequests).hasSize(1);
            pushStatus(cdp, SyncIndicator.INTERRUPTED);
            awaitCount(resumeRequests, 2);
            quietPeriod();
            assertThat(resumeRequests).hasSize(2);
            assertThat(cancelRequests).isEmpty();
        }
    }

    @Test
    void noSyncRequestIsSentWithoutCsrfToken() throws Exception {
        String chrome = findChromeBinary();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium required for browser DOM test");
        startServer("");

        try (CdpSession cdp = launchHeadlessChrome(chrome, baseUrl() + "/page?state=interrupted&csrf=none")) {
            assertThat(streamConnected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            awaitJsTrue(cdp, "document.querySelector('[data-sync-state=\"interrupted\"]') !== null");
            assertThat(cdp.evalString("document.querySelector('meta[name=\"_csrf\"]') === null"))
                    .isEqualTo("true");

            cdp.evalString("document.querySelector('[data-sync-cancel]').click(); 'clicked'");
            assertThat(cdp.evalString("document.querySelector('[data-sync-cancel]').disabled")).isEqualTo("true");
            pushStatus(cdp, SyncIndicator.RUNNING);
            pushStatus(cdp, SyncIndicator.INTERRUPTED);
            quietPeriod();

            assertThat(resumeRequests).isEmpty();
            assertThat(cancelRequests).isEmpty();
        }
    }

    private void startServer(final String cancelToastHtml) {
        registerClasspathAsset("/webjars/bootstrap/dist/css/bootstrap.min.css",
                WEBJARS.fullPath("bootstrap", "dist/css/bootstrap.min.css"), "text/css");
        registerClasspathAsset("/webjars/bootstrap-icons/font/bootstrap-icons.min.css",
                WEBJARS.fullPath("bootstrap-icons", "font/bootstrap-icons.min.css"), "text/css");
        registerClasspathAsset("/webjars/bootstrap/dist/js/bootstrap.bundle.min.js",
                WEBJARS.fullPath("bootstrap", "dist/js/bootstrap.bundle.min.js"),
                "application/javascript");
        registerClasspathAsset("/webjars/htmx.org/dist/htmx.min.js",
                WEBJARS.fullPath("htmx.org", "dist/htmx.min.js"), "application/javascript");
        registerClasspathAsset("/themes/codex/codex.css", "static/themes/codex/codex.css", "text/css");
        registerClasspathAsset("/js/csrf.js", "static/js/csrf.js", "application/javascript");
        registerClasspathAsset("/js/notifications.js", "static/js/notifications.js", "application/javascript");

        server.createContext("/page", exchange -> {
            String query = exchange.getRequestURI().getQuery() == null ? "" : exchange.getRequestURI().getQuery();
            SyncIndicator indicator = query.contains("state=interrupted") ? SyncIndicator.INTERRUPTED
                    : SyncIndicator.RUNNING;
            ToastRegionViewModel region = new ToastRegionViewModel(
                    List.of(), "/notifications/stream", "/notifications/ack", indicator);
            StringOutput htmlOut = new StringOutput();
            Content mainBody = out -> out.writeContent("<article id=\"reading-view\">Stable reading text</article>");
            templateEngine.render("codex/layout/page.jte", Map.of(
                    "title", "Sync Browser Test",
                    "nav", de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel.create(null, true),
                    "csrf", new CsrfViewModel("_csrf", "X-CSRF-TOKEN", EXPECTED_CSRF),
                    "toastRegion", region,
                    "content", mainBody), htmlOut);
            String html = htmlOut.toString();
            if (query.contains("csrf=none")) {
                html = html.replaceAll("<meta name=\"_csrf[^>]*>", "");
            }
            writeResponse(exchange, HTTP_OK, "text/html; charset=UTF-8", html);
        });

        server.createContext("/notifications/stream", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "private, no-store");
            exchange.sendResponseHeaders(HTTP_OK, 0);
            OutputStream sseOut = exchange.getResponseBody();
            sseOut.write(": connected\n\n".getBytes(StandardCharsets.UTF_8));
            sseOut.flush();
            openSseStreams.add(sseOut);
            streamConnected.countDown();
        });

        server.createContext("/notifications/ack", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(HTTP_NO_CONTENT, -1);
            exchange.close();
        });

        server.createContext("/library/sync/resume", exchange -> {
            resumeRequests.add(describe(exchange));
            exchange.getRequestBody().readAllBytes();
            writeResponse(exchange, HTTP_OK, "text/html; charset=UTF-8", "");
        });

        server.createContext("/library/sync/cancel", exchange -> {
            cancelRequests.add(describe(exchange));
            exchange.getRequestBody().readAllBytes();
            writeResponse(exchange, HTTP_OK, "text/html; charset=UTF-8", cancelToastHtml);
        });

        server.start();
    }

    /** Request description: CSRF header value and HX-Request header, only for POST requests. */
    private static String describe(final HttpExchange exchange) {
        if (!"POST".equals(exchange.getRequestMethod())) {
            return "unexpected-method:" + exchange.getRequestMethod();
        }
        return exchange.getRequestHeaders().getFirst("X-CSRF-TOKEN") + "|"
                + exchange.getRequestHeaders().getFirst("HX-Request");
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Pushes a {@code sync-status} SSE event and waits until the browser applied it to the DOM. */
    private void pushStatus(final CdpSession cdp, final SyncIndicator indicator) throws Exception {
        String marker = "m" + markerSeq.incrementAndGet();
        StringOutput out = new StringOutput();
        templateEngine.render("codex/fragments/syncStatus.jte", Map.of("indicator", indicator), out);
        String html = "<span data-marker=\"" + marker + "\" hidden></span>" + out;
        StringBuilder frame = new StringBuilder("event:sync-status\n");
        for (String line : html.split("\n", -1)) {
            frame.append("data:").append(line).append('\n');
        }
        frame.append('\n');
        byte[] bytes = frame.toString().getBytes(StandardCharsets.UTF_8);
        for (OutputStream stream : openSseStreams) {
            stream.write(bytes);
            stream.flush();
        }
        awaitJsTrue(cdp, "document.querySelector('[data-sync-status] [data-marker=\"" + marker + "\"]') !== null");
    }

    private static void awaitCount(final List<String> requests, final int expected) {
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        while (System.nanoTime() < deadline && requests.size() < expected) {
            LockSupport.parkNanos(POLL_PARK_NANOS);
        }
        assertThat(requests).hasSizeGreaterThanOrEqualTo(expected);
    }

    /** Lets a request that would wrongly be sent arrive; negative assertions need a bounded observation window. */
    private static void quietPeriod() {
        LockSupport.parkNanos(QUIET_PERIOD_NANOS);
    }

    private String renderToastFragment(final List<ToastViewModel> toasts) {
        StringOutput out = new StringOutput();
        templateEngine.render("codex/fragments/toasts.jte", Map.of("toasts", toasts), out);
        return out.toString();
    }

    private void registerClasspathAsset(final String route, final String classpathLocation,
                                        final String contentType) {
        server.createContext(route, exchange -> {
            ClassPathResource resource = new ClassPathResource(classpathLocation);
            try (InputStream in = resource.getInputStream()) {
                byte[] data = in.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(HTTP_OK, data.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(data);
                }
            }
        });
    }

    private static void writeResponse(final HttpExchange exchange, final int status, final String contentType,
                                      final String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
        exchange.close();
    }

    private static void awaitJsTrue(final CdpSession cdp, final String booleanExpression) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        while (System.nanoTime() < deadline) {
            if ("true".equals(cdp.evalString("Boolean(" + booleanExpression + ").toString()"))) {
                return;
            }
            LockSupport.parkNanos(POLL_PARK_NANOS);
        }
        throw new AssertionError("Timed out waiting for JS condition: " + booleanExpression);
    }

    private static String findChromeBinary() {
        for (String candidate : List.of("/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/chromium-browser")) {
            if (Files.isExecutable(Path.of(candidate))) {
                return candidate;
            }
        }
        return null;
    }

    private CdpSession launchHeadlessChrome(final String binary, final String targetUrl) throws Exception {
        int debugPort;
        try (var socket = new java.net.ServerSocket(0)) {
            debugPort = socket.getLocalPort();
        }
        chromeProcess = new ProcessBuilder(
                binary, "--headless=new", "--no-sandbox", "--disable-gpu", "--disable-dev-shm-usage",
                "--user-data-dir=" + profileDir.toAbsolutePath(),
                "--remote-debugging-port=" + debugPort, targetUrl)
                .redirectErrorStream(true)
                .start();
        HttpClient client = HttpClient.newHttpClient();
        return new CdpSession(client, URI.create(pollPageDebuggerUrl(client, debugPort)));
    }

    private static String pollPageDebuggerUrl(final HttpClient client, final int debugPort) throws Exception {
        URI listUri = URI.create("http://127.0.0.1:" + debugPort + "/json/list");
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        while (System.nanoTime() < deadline) {
            try {
                HttpResponse<String> res = client.send(
                        HttpRequest.newBuilder(listUri).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == HTTP_OK) {
                    List<Object> targets = JsonParserFactory.getJsonParser().parseList(res.body());
                    for (Object item : targets) {
                        if (item instanceof Map<?, ?> map && "page".equals(map.get("type"))
                                && map.get("webSocketDebuggerUrl") instanceof String ws) {
                            return ws;
                        }
                    }
                }
            } catch (IOException ignored) {
                // Chrome still starting up.
            }
            LockSupport.parkNanos(POLL_PARK_NANOS);
        }
        throw new IllegalStateException("Headless Chrome DevTools endpoint did not become ready.");
    }

    /** Minimal JDK WebSocket client for Chrome DevTools Runtime.evaluate calls. */
    private static final class CdpSession implements AutoCloseable {

        private final AtomicInteger idSeq = new AtomicInteger(1);
        private final Map<Integer, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
        private final WebSocket webSocket;

        CdpSession(final HttpClient client, final URI wsUri) {
            this.webSocket = client.newWebSocketBuilder().buildAsync(wsUri, new WebSocket.Listener() {
                private final StringBuilder buffer = new StringBuilder();

                @Override
                public CompletableFuture<?> onText(final WebSocket ws, final CharSequence data,
                                                   final boolean last) {
                    buffer.append(data);
                    if (last) {
                        String message = buffer.toString();
                        buffer.setLength(0);
                        Map<String, Object> parsed = JsonParserFactory.getJsonParser().parseMap(message);
                        if (parsed.get("id") instanceof Number num) {
                            CompletableFuture<String> future = pending.remove(num.intValue());
                            if (future != null) {
                                future.complete(message);
                            }
                        }
                    }
                    ws.request(1);
                    return null;
                }
            }).join();
        }

        String evalString(final String expression) throws Exception {
            int callId = idSeq.getAndIncrement();
            CompletableFuture<String> reply = new CompletableFuture<>();
            pending.put(callId, reply);
            String escaped = expression.replace("\\", "\\\\").replace("\"", "\\\"");
            String cmd = "{\"id\":" + callId + ",\"method\":\"Runtime.evaluate\","
                    + "\"params\":{\"expression\":\"" + escaped + "\",\"returnByValue\":true}}";
            webSocket.sendText(cmd, true).join();
            String raw = reply.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Map<String, Object> root = JsonParserFactory.getJsonParser().parseMap(raw);
            if (root.get("result") instanceof Map<?, ?> res
                    && res.get("result") instanceof Map<?, ?> inner
                    && inner.get("value") != null) {
                return String.valueOf(inner.get("value"));
            }
            return "";
        }

        @Override
        public void close() {
            webSocket.abort();
        }
    }
}
