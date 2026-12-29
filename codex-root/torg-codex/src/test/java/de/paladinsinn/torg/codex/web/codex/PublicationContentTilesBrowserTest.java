/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.paladinsinn.torg.codex.web.ChromeProcesses;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Real headless Chrome/Chromium behavioral test verifying publication tile keyboard navigation,
 * signed-out non-interactivity, htmx filtering/sorting/history/reload, clear vs. reset, and
 * failed partial-response resilience (T016, US2).
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/publication-content-tiles-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/publication-content-tiles-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class PublicationContentTilesBrowserTest {

    private static final int HTTP_INTERNAL_ERROR = 500;
    private static final int TIMEOUT_SECONDS = 15;
    private static final long POLL_PARK_NANOS = Duration.ofMillis(25).toNanos();
    /**
     * htmx has initialised the document and no request, swap or settle is pending. htmx only binds its
     * handlers on {@code DOMContentLoaded} and processes swapped content after the settle delay, so
     * {@code typeof window.htmx} or the presence of result rows alone is not enough before the next
     * htmx action: an action on an unprocessed element is lost or falls back to plain navigation.
     */
    private static final String HTMX_SETTLED = "document.readyState === 'complete' && typeof window.htmx === 'object'"
            + " && document.querySelector('.htmx-request, .htmx-swapping, .htmx-settling') === null";
    private static final String PAID_A_UUID = "e9c00000-0001-4000-8000-000000000001";

    private static final RequestPostProcessor PAID_A_OWNER = user("browser-paid-a")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_pct-paid-a")));

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;
    private HttpServer server;
    private Process chromeProcess;
    private Path profileDir;

    @BeforeEach
    void setUp() throws IOException {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        profileDir = Files.createTempDirectory("torg-codex-pct-chrome-");
    }

    @AfterEach
    void tearDown() throws IOException {
        ChromeProcesses.stop(chromeProcess);
        if (server != null) {
            server.stop(0);
        }
        ChromeProcesses.deleteProfile(profileDir);
    }

    @Test
    void signedInKeyboardNavigationHtmxHistoryClearAndFailedPartialBehaveCorrectlyWhileSignedOutIsInert()
            throws Exception {
        String chromeBinary = findChromeBinary();
        Assumptions.assumeTrue(chromeBinary != null, "Headless Chrome/Chromium binary is required for browser test");

        AtomicBoolean signedIn = new AtomicBoolean(false);
        AtomicBoolean failNextHx = new AtomicBoolean(false);

        server.createContext("/", exchange -> {
            try {
                handleExchange(exchange, signedIn, failNextHx);
            } catch (Exception e) {
                byte[] msg = e.toString().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(HTTP_INTERNAL_ERROR, msg.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(msg);
                }
            }
        });
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        // 1. Signed-out on Core Rulebook: tiles are readable, not in Tab sequence, and inert on click
        try (CdpSession cdp = launchHeadlessChrome(chromeBinary, baseUrl + "/publications/core-rulebook")) {
            awaitJsTrue(cdp, "document.readyState === 'complete' && document.querySelector('[aria-labelledby=\"publication-content-heading\"]') !== null");
            assertThat(cdp.evalString(
                    "document.querySelectorAll('[aria-labelledby=\"publication-content-heading\"] a, "
                    + "[aria-labelledby=\"publication-content-heading\"] [tabindex]').length.toString()"))
                    .isEqualTo("0");
            cdp.evalString("(() => { document.querySelector('[aria-labelledby=\"publication-content-heading\"] .card').click(); return 'ok'; })()");
            assertThat(cdp.evalString("window.location.pathname")).isEqualTo("/publications/core-rulebook");
        } finally {
            stopChrome();
        }

        // 2. Signed-in on Paid A: keyboard focus + Enter activates Spells tile, filters, sorts, fails safely, clears, and navigates history
        signedIn.set(true);
        try (CdpSession cdp = launchHeadlessChrome(chromeBinary, baseUrl + "/publications/pct-paid-a")) {
            awaitJsTrue(cdp, "document.readyState === 'complete' && document.querySelector('[aria-labelledby=\"publication-content-heading\"] a') !== null");

            // Focus Spells tile link and activate via Enter key
            cdp.evalString("(() => { document.querySelector('[aria-labelledby=\"publication-content-heading\"] a[href*=\"/spells\"]').focus(); return 'ok'; })()");
            assertThat(cdp.evalString("document.activeElement.getAttribute('href')"))
                    .isEqualTo("/spells?publication=" + PAID_A_UUID);
            cdp.pressEnter();

            awaitJsTrue(cdp, "window.location.pathname === '/spells' && window.location.search.includes('publication=" + PAID_A_UUID + "') && document.querySelector('#catalog-results') !== null && " + HTMX_SETTLED);
            assertThat(cdp.evalString("document.querySelector('#catalog-results').textContent"))
                    .contains("PCT Paid Sourcebook A")
                    .contains("PCT Paid A Only Spell")
                    .contains("PCT Shared Spell");

            // Search via htmx while keeping publication filter
            cdp.evalString("(() => { const q = document.getElementById('filter-q'); q.value = 'Shared'; window.htmx.trigger(document.getElementById('catalog-filter-form'), 'submit'); return 'ok'; })()");
            awaitJsTrue(cdp, "window.location.search.includes('q=Shared') && document.querySelectorAll('#catalog-results tbody tr').length === 1 && " + HTMX_SETTLED);
            assertThat(cdp.evalString("window.location.search")).contains("publication=" + PAID_A_UUID);

            // Failed partial request leaves current results and URL intact
            cdp.evalString("(() => { window.__hxErrors = 0; document.body.addEventListener('htmx:response:error', () => { window.__hxErrors++; }); return 'ok'; })()");
            failNextHx.set(true);
            cdp.evalString("(() => { document.querySelector('#catalog-results thead a[href*=\"sort=name\"]').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "window.__hxErrors === 1 && " + HTMX_SETTLED);
            assertThat(failNextHx).as("simulated partial error must have been consumed by an htmx request").isFalse();
            assertThat(cdp.evalString("window.location.search"))
                    .contains("publication=" + PAID_A_UUID)
                    .contains("q=Shared");
            assertThat(cdp.evalString("document.querySelector('#catalog-results').textContent"))
                    .contains("PCT Paid Sourcebook A")
                    .contains("PCT Shared Spell");

            // Successful htmx sort preserves publication and q
            cdp.evalString("(() => { document.querySelector('#catalog-results thead a[href*=\"sort=name\"]').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "window.location.search.includes('dir=desc') && " + HTMX_SETTLED);
            assertThat(cdp.evalString("window.location.search")).contains("publication=" + PAID_A_UUID);

            // Reload preserves publication filter
            // Mark the current document so the wait cannot succeed before the reload replaces it.
            cdp.evalString("(() => { window.__beforeReload = true; window.location.reload(); return 'ok'; })()");
            awaitJsTrue(cdp, "window.__beforeReload === undefined && document.readyState === 'complete' && document.querySelector('#catalog-results') !== null && window.location.search.includes('dir=desc')");
            assertThat(cdp.evalString("document.querySelector('#catalog-results').textContent"))
                    .contains("PCT Paid Sourcebook A");

            // Clear publication preserves q and sort, removes hidden publication input
            cdp.evalString("(() => { document.querySelector('a[data-clear-publication]').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "document.readyState === 'complete' && !window.location.search.includes('publication=') && document.getElementById('filter-q') !== null");
            assertThat(cdp.evalString("window.location.search")).contains("q=Shared").contains("dir=desc");
            assertThat(cdp.evalString("document.querySelector('input[name=\"publication\"]') === null"))
                    .isEqualTo("true");

            // Resubmitting form after clearing does not resurrect publication
            cdp.evalString("(() => { const q = document.getElementById('filter-q'); q.value = 'Core'; window.htmx.trigger(document.getElementById('catalog-filter-form'), 'submit'); return 'ok'; })()");
            awaitJsTrue(cdp, "window.location.search.includes('q=Core') && " + HTMX_SETTLED);
            assertThat(cdp.evalString("window.location.search")).doesNotContain("publication=");

            // Back/Forward navigation restores complete filtered page and does not leak stale caller cache
            cdp.evalString("(() => { window.history.back(); return 'ok'; })()");
            awaitJsTrue(cdp, "document.readyState === 'complete' && window.location.search.includes('q=Shared')");
            cdp.evalString("(() => { window.history.back(); return 'ok'; })()");
            awaitJsTrue(cdp, "document.readyState === 'complete' && window.location.search.includes('publication=" + PAID_A_UUID + "') && document.querySelector('#catalog-results') !== null");
            assertThat(cdp.evalString("document.querySelector('#catalog-results').textContent"))
                    .contains("PCT Paid Sourcebook A");
        } finally {
            stopChrome();
        }
    }

    @Test
    void aFailedTableUpdateKeepsItsErrorAnnouncement() throws Exception {
        String chromeBinary = findChromeBinary();
        Assumptions.assumeTrue(chromeBinary != null, "Headless Chrome/Chromium binary is required for browser test");

        AtomicBoolean signedIn = new AtomicBoolean(true);
        AtomicBoolean failNextHx = new AtomicBoolean(false);
        server.createContext("/", exchange -> {
            try {
                handleExchange(exchange, signedIn, failNextHx);
            } catch (Exception e) {
                byte[] msg = e.toString().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(HTTP_INTERNAL_ERROR, msg.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(msg);
                }
            }
        });
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        String sortLink = "document.querySelector('#catalog-results thead a[href*=\"sort=name\"]')";
        String status = "document.getElementById('catalog-status').textContent";

        try (CdpSession cdp = launchHeadlessChrome(chromeBinary, baseUrl + "/spells?publication=" + PAID_A_UUID)) {
            awaitJsTrue(cdp, "document.querySelector('#catalog-results') !== null && " + HTMX_SETTLED);

            // A successful update announces its results.
            cdp.evalString("(() => { " + sortLink + ".click(); return 'ok'; })()");
            awaitJsTrue(cdp, "window.location.search.includes('sort=name') && " + HTMX_SETTLED);
            assertThat(cdp.evalString(status)).startsWith("Showing ");
            String search = cdp.evalString("window.location.search");

            // A failed update swaps nothing; the error stays announced and is not replaced by the old results.
            failNextHx.set(true);
            cdp.evalString("(() => { " + sortLink + ".click(); return 'ok'; })()");
            awaitJsTrue(cdp, status + " === 'Could not update results. Please try again.' && " + HTMX_SETTLED);
            assertThat(failNextHx).as("simulated partial error must have been consumed by an htmx request").isFalse();
            assertThat(cdp.evalString(status)).isEqualTo("Could not update results. Please try again.");
            assertThat(cdp.evalString("window.location.search")).isEqualTo(search);
        } finally {
            stopChrome();
        }
    }

    private void handleExchange(
            final HttpExchange exchange,
            final AtomicBoolean signedIn,
            final AtomicBoolean failNextHx) throws Exception {
        URI uri = exchange.getRequestURI();
        String path = uri.getPath();
        String hxRequest = exchange.getRequestHeaders().getFirst("HX-Request");
        String hxTarget = exchange.getRequestHeaders().getFirst("HX-Target");

        if ("true".equalsIgnoreCase(hxRequest) && failNextHx.compareAndSet(true, false)) {
            byte[] err = "Simulated partial error".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(HTTP_INTERNAL_ERROR, err.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(err);
            }
            return;
        }

        String targetUrl = uri.getRawQuery() == null || uri.getRawQuery().isEmpty()
                ? path
                : path + "?" + uri.getRawQuery();
        // The visitor has decided about the cookies; the consent dialog would lock the page (ADR-067).
        MockHttpServletRequestBuilder req = get(targetUrl).cookie(new Cookie("TORG_CONSENT", "1"));
        if (signedIn.get()) {
            req.with(PAID_A_OWNER);
        }
        if (hxRequest != null) {
            req.header("HX-Request", hxRequest);
        }
        if (hxTarget != null) {
            req.header("HX-Target", hxTarget);
        }

        MockHttpServletResponse response;
        synchronized (mockMvc) {
            response = mockMvc.perform(req).andReturn().getResponse();
        }
        byte[] body = response.getContentAsByteArray();
        String contentType = response.getContentType();
        if (contentType != null) {
            exchange.getResponseHeaders().set("Content-Type", contentType);
        }
        for (String headerName : response.getHeaderNames()) {
            if (!"Content-Length".equalsIgnoreCase(headerName) && !"Content-Type".equalsIgnoreCase(headerName)) {
                exchange.getResponseHeaders().put(headerName, response.getHeaders(headerName));
            }
        }
        exchange.sendResponseHeaders(response.getStatus(), body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
    }

    private static void awaitJsTrue(final CdpSession cdp, final String expression) {
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        String lastState = "";
        while (System.nanoTime() < deadline) {
            try {
                if ("true".equals(cdp.evalString("Boolean(" + expression + ").toString()"))) {
                    return;
                }
                lastState = cdp.evalString("window.location.href + ' | ' + document.readyState + ' | ' + (document.body ? document.body.innerText.slice(0, 120) : 'no-body')");
            } catch (RuntimeException ignored) {
                // Page may be mid-navigation.
            }
            LockSupport.parkNanos(POLL_PARK_NANOS);
        }
        throw new AssertionError("Timed out waiting for JS condition: " + expression + " (last=" + lastState + ")");
    }

    private void stopChrome() {
        ChromeProcesses.stop(chromeProcess);
        chromeProcess = null;
    }

    private CdpSession launchHeadlessChrome(final String chromeBinary, final String initialUrl) throws Exception {
        int debugPort;
        try (var socket = new java.net.ServerSocket(0)) {
            debugPort = socket.getLocalPort();
        }
        chromeProcess = new ProcessBuilder(
                chromeBinary,
                "--headless=new",
                "--no-sandbox",
                "--disable-gpu",
                "--disable-extensions",
                "--remote-debugging-port=" + debugPort,
                "--user-data-dir=" + profileDir.toAbsolutePath(),
                initialUrl)
                .redirectErrorStream(true)
                .start();

        String wsUrl = awaitPageWebSocketUrl(debugPort);
        return new CdpSession(wsUrl);
    }

    private static String awaitPageWebSocketUrl(final int port) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        Pattern wsPattern = Pattern.compile(
                "\"type\"\\s*:\\s*\"page\"[\\s\\S]*?\"webSocketDebuggerUrl\"\\s*:\\s*\"([^\"]+)\"");
        while (System.nanoTime() < deadline) {
            try {
                HttpResponse<String> resp = client.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/list")).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                Matcher matcher = wsPattern.matcher(resp.body());
                if (matcher.find()) {
                    return matcher.group(1);
                }
            } catch (IOException ignored) {
                // Chrome still starting.
            }
            LockSupport.parkNanos(POLL_PARK_NANOS);
        }
        throw new IllegalStateException("Chrome DevTools endpoint did not become ready on port " + port);
    }

    private static String findChromeBinary() {
        for (String candidate : List.of("google-chrome", "chromium", "chromium-browser")) {
            try {
                Process p = new ProcessBuilder("which", candidate).start();
                if (p.waitFor(2, TimeUnit.SECONDS) && p.exitValue() == 0) {
                    return candidate;
                }
            } catch (Exception ignored) {
                // Try next candidate.
            }
        }
        return null;
    }

    private static final class CdpSession implements AutoCloseable {
        private final WebSocket webSocket;
        private final AtomicInteger nextId = new AtomicInteger(1);
        private final Map<Integer, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
        private final StringBuilder buffer = new StringBuilder();
        private final Pattern idPattern = Pattern.compile("\"id\"\\s*:\\s*(\\d+)");
        private final Pattern valuePattern = Pattern.compile("\"value\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*+)\"");

        private CdpSession(final String wsUrl) throws Exception {
            CountDownLatch opened = new CountDownLatch(1);
            AtomicReference<Throwable> err = new AtomicReference<>();
            this.webSocket = HttpClient.newHttpClient().newWebSocketBuilder()
                    .buildAsync(URI.create(wsUrl), new WebSocket.Listener() {
                        @Override
                        public void onOpen(final WebSocket ws) {
                            opened.countDown();
                            ws.request(1);
                        }

                        @Override
                        public CompletionStage<?> onText(final WebSocket ws, final CharSequence data, final boolean last) {
                            buffer.append(data);
                            if (last) {
                                String msg = buffer.toString();
                                buffer.setLength(0);
                                Matcher m = idPattern.matcher(msg);
                                if (m.find()) {
                                    CompletableFuture<String> future = pending.remove(Integer.parseInt(m.group(1)));
                                    if (future != null) {
                                        future.complete(msg);
                                    }
                                }
                            }
                            ws.request(1);
                            return null;
                        }

                        @Override
                        public void onError(final WebSocket ws, final Throwable error) {
                            err.set(error);
                            opened.countDown();
                        }
                    })
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            opened.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (err.get() != null) {
                throw new IllegalStateException("CDP connection error", err.get());
            }
        }

        private String evalString(final String js) {
            int id = nextId.getAndIncrement();
            String escaped = js.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
            String payload = "{\"id\":" + id + ",\"method\":\"Runtime.evaluate\",\"params\":{\"expression\":\"String("
                    + escaped + ")\",\"returnByValue\":true}}";
            String response = sendAndAwait(id, payload);
            Matcher m = valuePattern.matcher(response);
            if (!m.find()) {
                throw new IllegalStateException("Unexpected CDP eval response: " + response);
            }
            return m.group(1)
                    .replace("\\\"", "\"")
                    .replace("\\n", "\n")
                    .replace("\\\\", "\\");
        }

        private void pressEnter() {
            int id1 = nextId.getAndIncrement();
            sendAndAwait(id1, "{\"id\":" + id1 + ",\"method\":\"Input.dispatchKeyEvent\","
                    + "\"params\":{\"type\":\"keyDown\",\"key\":\"Enter\",\"code\":\"Enter\",\"windowsVirtualKeyCode\":13}}");
            int id2 = nextId.getAndIncrement();
            sendAndAwait(id2, "{\"id\":" + id2 + ",\"method\":\"Input.dispatchKeyEvent\","
                    + "\"params\":{\"type\":\"keyUp\",\"key\":\"Enter\",\"code\":\"Enter\",\"windowsVirtualKeyCode\":13}}");
        }

        private String sendAndAwait(final int id, final String payload) {
            CompletableFuture<String> future = new CompletableFuture<>();
            pending.put(id, future);
            webSocket.sendText(payload, true);
            try {
                return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (Exception e) {
                pending.remove(id);
                throw new IllegalStateException("CDP command timed out: " + payload, e);
            }
        }

        @Override
        public void close() {
            try {
                webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(2, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                webSocket.abort();
            }
        }
    }
}
