/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.web.ChromeProcesses;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import gg.jte.Content;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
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
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real headless Chrome/Chromium test for the prominent notification presentation (ADR-024
 * decision 5): top-center placement over the content column, solid severity colours, the bell
 * with unread counter and tab-local history, history clearing for signed-out pages, and the live
 * library sync indicator driven by {@code sync-status} SSE frames.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class NotificationBellBrowserTest {

    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000be");
    private static final int HTTP_OK = 200;
    private static final int HTTP_NO_CONTENT = 204;
    /** Resolves the classpath location of a WebJar asset for the WebJar version on the classpath. */
    private static final WebJarVersionLocator WEBJARS = new WebJarVersionLocator();
    private static final int TIMEOUT_SECONDS = 10;
    private static final long POLL_PARK_NANOS = Duration.ofMillis(25).toNanos();
    private static final String CSRF = "bell-browser-test-csrf";
    private static final String SIDEBAR_BELL = ".codex-sidebar [data-notification-bell]";
    private static final String SIDEBAR_UNREAD = SIDEBAR_BELL + " [data-notification-unread]";
    private static final String SIDEBAR_ITEMS = SIDEBAR_BELL + " [data-notification-list] li";

    @Autowired
    private TemplateEngine templateEngine;

    @Autowired
    private ToastViewModelMapper toastMapper;

    private HttpServer server;
    private Process chromeProcess;
    private Path profileDir;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        profileDir = Files.createTempDirectory("torg-codex-bell-chrome-");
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
    void bellHistorySyncIndicatorAndPlacementWorkAcrossReloadsAndSignOut() throws Exception {
        String chromeBinary = findChromeBinary();
        Assumptions.assumeTrue(chromeBinary != null, "Headless Chrome/Chromium required for browser DOM test");

        UUID ssrInfoId = UUID.randomUUID();
        UUID liveCompletionId = UUID.randomUUID();
        UUID laterWarningId = UUID.randomUUID();
        ToastViewModel ssrInfo = toastMapper.toViewModel(new UserNotification(
                ssrInfoId, NotificationSeverity.INFO, "Library Sync Started",
                "Loading in background", Instant.now(), null));
        ToastViewModel liveCompletion = toastMapper.toViewModel(new UserNotification(
                liveCompletionId, NotificationSeverity.SUCCESS, "Library Sync Complete",
                "All books <ready>", Instant.now(), NotificationAction.reloadCurrentPage("Reload page")));
        ToastViewModel laterWarning = toastMapper.toViewModel(new UserNotification(
                laterWarningId, NotificationSeverity.WARNING, "Maintenance Notice",
                "Short downtime tonight", Instant.now(), null));

        List<OutputStream> openStreams = new CopyOnWriteArrayList<>();
        AtomicInteger renderCount = new AtomicInteger();

        registerClasspathAsset("/webjars/bootstrap/dist/css/bootstrap.min.css",
                WEBJARS.fullPath("bootstrap", "dist/css/bootstrap.min.css"), "text/css");
        registerClasspathAsset("/webjars/bootstrap-icons/font/bootstrap-icons.min.css",
                WEBJARS.fullPath("bootstrap-icons", "font/bootstrap-icons.min.css"), "text/css");
        registerClasspathAsset("/webjars/bootstrap/dist/js/bootstrap.bundle.min.js",
                WEBJARS.fullPath("bootstrap", "dist/js/bootstrap.bundle.min.js"), "application/javascript");
        registerClasspathAsset("/webjars/htmx.org/dist/htmx.min.js",
                WEBJARS.fullPath("htmx.org", "dist/htmx.min.js"), "application/javascript");
        registerClasspathAsset("/themes/codex/codex.css", "static/themes/codex/codex.css", "text/css");
        registerClasspathAsset("/torg/js/csrf.js", "META-INF/resources/torg/js/csrf.js", "application/javascript");
        registerClasspathAsset("/torg/css/messages.css", "META-INF/resources/torg/css/messages.css", "text/css");
        registerClasspathAsset("/torg/js/messages.js", "META-INF/resources/torg/js/messages.js",
                "application/javascript");
        registerClasspathAsset("/js/notifications.js", "static/js/notifications.js", "application/javascript");

        server.createContext("/page", exchange -> {
            int render = renderCount.incrementAndGet();
            ToastRegionViewModel region = new ToastRegionViewModel(List.of(ssrInfo),
                    "/notifications/stream", "/notifications/ack", SyncIndicator.RUNNING);
            writeResponse(exchange, renderPage(true, region, render));
        });
        server.createContext("/signed-out", exchange ->
                writeResponse(exchange, renderPage(false, ToastRegionViewModel.empty(), 0)));
        server.createContext("/notifications/stream", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=UTF-8");
            exchange.sendResponseHeaders(HTTP_OK, 0);
            OutputStream out = exchange.getResponseBody();
            out.write(": connected\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            openStreams.add(out);
        });
        server.createContext("/notifications/ack", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(HTTP_NO_CONTENT, -1);
            exchange.close();
        });
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        try (CdpSession cdp = launchHeadlessChrome(chromeBinary, baseUrl + "/page")) {
            // 1. SSR toast is shown, recorded in the bell history as unread, sync indicator shows RUNNING
            awaitJsTrue(cdp, "document.readyState === 'complete' && document.querySelectorAll('.toast.show').length === 1");
            awaitJsTrue(cdp, "document.querySelector('" + SIDEBAR_UNREAD + "').textContent === '1'"
                    + " && !document.querySelector('" + SIDEBAR_UNREAD + "').classList.contains('d-none')");
            assertThat(cdp.evalString("document.querySelectorAll('[data-sync-status] [data-sync-state=\\'running\\']').length"))
                    .isEqualTo("2");

            // 2. Toasts sit top-center over the content column (right of the sidebar) on a solid colour
            String centerOffset = cdp.evalString("(() => {"
                    + " const region = document.getElementById('codex-toast-container').getBoundingClientRect();"
                    + " const sidebar = document.querySelector('.codex-sidebar').getBoundingClientRect();"
                    + " const contentCenter = sidebar.right + (window.innerWidth - sidebar.right) / 2;"
                    + " return String(Math.round(Math.abs((region.left + region.width / 2) - contentCenter)));"
                    + " })()");
            assertThat(Integer.parseInt(centerOffset)).isLessThanOrEqualTo(10);
            assertThat(cdp.evalString("String(Math.round(document.getElementById('codex-toast-container').getBoundingClientRect().top))"))
                    .isEqualTo("0");
            // INFO: gold of the sidebar separator (--codex-brand-accent) with dark brand text (ADR-024, 2026-12-15)
            assertThat(cdp.evalString("getComputedStyle(document.querySelector('.torg-toast-info')).backgroundColor"))
                    .isEqualTo("rgb(201, 154, 62)");
            assertThat(cdp.evalString("getComputedStyle(document.querySelector('.torg-toast-info')).color"))
                    .isEqualTo("rgb(27, 36, 50)");
            assertThat(cdp.evalString("getComputedStyle(document.querySelector('.torg-toast-info')).backgroundImage"))
                    .isEqualTo("none");

            // 3. Live toast + sync completion arrive over SSE: counter 2, indicator becomes the reload button
            awaitStreams(openStreams, 1);
            pushEvent(openStreams, "toast", liveCompletionId.toString(), renderToasts(List.of(liveCompletion)));
            pushEvent(openStreams, "sync-status", null, renderSyncStatus(SyncIndicator.UPDATED));
            awaitJsTrue(cdp, "document.querySelector('" + SIDEBAR_UNREAD + "').textContent === '2'");
            awaitJsTrue(cdp, "document.querySelectorAll('[data-sync-status] [data-sync-state=\\'updated\\']').length === 2"
                    + " && document.querySelectorAll('[data-sync-status] [data-sync-state=\\'running\\']').length === 0");
            assertThat(cdp.evalString("document.querySelector('" + SIDEBAR_BELL + " button').getAttribute('aria-label')"))
                    .isEqualTo("Notifications (2 unread)");

            // 4. Opening the bell lists newest first (text-escaped) and marks everything read
            cdp.evalString("(() => { document.querySelector('" + SIDEBAR_BELL + " button').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "document.querySelector('" + SIDEBAR_BELL + " .dropdown-menu').classList.contains('show')"
                    + " && document.querySelector('" + SIDEBAR_UNREAD + "').classList.contains('d-none')");
            assertThat(cdp.evalString("(() => {"
                    + " const menu = document.querySelector('" + SIDEBAR_BELL + " .dropdown-menu').getBoundingClientRect();"
                    + " const hit = document.elementFromPoint(menu.left + menu.width / 2, menu.top + menu.height / 2);"
                    + " return String(hit !== null && hit.closest('.torg-bell-menu') !== null);"
                    + " })()"))
                    .as("open bell list must paint above the positioned content card")
                    .isEqualTo("true");
            assertThat(cdp.evalString("String(document.querySelectorAll('" + SIDEBAR_ITEMS + "').length)")).isEqualTo("2");
            assertThat(cdp.evalString("document.querySelector('" + SIDEBAR_ITEMS + "').textContent"))
                    .contains("Library Sync Complete", "All books <ready>", "Reload page");
            assertThat(cdp.evalString("String(document.querySelector('" + SIDEBAR_ITEMS + " [data-reload-page]') !== null)"))
                    .isEqualTo("true");
            assertThat(cdp.evalString("document.querySelectorAll('" + SIDEBAR_ITEMS + "')[1].textContent"))
                    .contains("Library Sync Started");

            cdp.evalString("(() => { document.querySelector('" + SIDEBAR_BELL + " button').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "!document.querySelector('.codex-sidebar').classList.contains('torg-bell-raised')");

            // 5. The sync indicator's reload button reloads the page; history survives, replayed SSR toast is not re-recorded
            cdp.evalString("(() => { document.querySelector('.codex-sidebar [data-sync-state=\\'updated\\']').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "document.readyState === 'complete' && document.body.getAttribute('data-render') === '2'");
            awaitJsTrue(cdp, "document.querySelectorAll('" + SIDEBAR_ITEMS + "').length === 2");
            assertThat(cdp.evalString("String(document.querySelector('" + SIDEBAR_UNREAD + "').classList.contains('d-none'))"))
                    .isEqualTo("true");

            // 6. A signed-out page has no bell and wipes the tab history
            cdp.evalString("(() => { window.location.href = '/signed-out'; return 'ok'; })()");
            awaitJsTrue(cdp, "document.readyState === 'complete' && window.location.pathname === '/signed-out'");
            assertThat(cdp.evalString("String(document.querySelector('[data-notification-bell]') === null)")).isEqualTo("true");
            assertThat(cdp.evalString("String(window.sessionStorage.getItem('torg.codex.notificationHistory'))"))
                    .isEqualTo("null");

            // 7. Signed in again: nothing of the time before the sign-out is left, neither the history nor the ids of
            // the shown toasts, so the stub's page toast is new again; a new notification counts, Clear empties the list
            openStreams.clear();
            cdp.evalString("(() => { window.location.href = '/page'; return 'ok'; })()");
            awaitJsTrue(cdp, "document.readyState === 'complete' && window.location.pathname === '/page'"
                    + " && document.querySelector('" + SIDEBAR_BELL + " [data-notification-empty]') !== null");
            assertThat(cdp.evalString("String(document.querySelectorAll('" + SIDEBAR_ITEMS + "').length)")).isEqualTo("1");
            assertThat(cdp.evalString("document.querySelector('" + SIDEBAR_ITEMS + "').textContent"))
                    .contains("Library Sync Started");
            awaitStreams(openStreams, 1);
            pushEvent(openStreams, "toast", laterWarningId.toString(), renderToasts(List.of(laterWarning)));
            awaitJsTrue(cdp, "document.querySelector('" + SIDEBAR_UNREAD + "').textContent === '2'"
                    + " && document.querySelectorAll('" + SIDEBAR_ITEMS + "').length === 2");
            cdp.evalString("(() => { document.querySelector('" + SIDEBAR_BELL + " button').click();"
                    + " document.querySelector('" + SIDEBAR_BELL + " [data-notification-clear]').click(); return 'ok'; })()");
            awaitJsTrue(cdp, "document.querySelectorAll('" + SIDEBAR_ITEMS + "').length === 0"
                    + " && !document.querySelector('" + SIDEBAR_BELL + " [data-notification-empty]').classList.contains('d-none')");
        }
    }

    private String renderPage(final boolean signedIn, final ToastRegionViewModel region, final int render) {
        StringOutput out = new StringOutput();
        Content main = output -> output.writeContent(
                "<script>document.body.setAttribute('data-render', '" + render + "');</script>"
                        + "<div class=\"card\" style=\"height: 1200px\"><div class=\"card-body\">"
                        + "Reading view</div></div>");
        // The history belongs to the signed-in user (ADR-024); the stub server renders in its own threads.
        if (signedIn) {
            SecurityContextHolder.getContext().setAuthentication(reader());
        }
        try {
            templateEngine.render("codex/layout/page.jte", Map.of(
                    "title", "Bell Test",
                    "nav", NavContextViewModel.create(null, signedIn),
                    "csrf", new CsrfViewModel("_csrf", "X-CSRF-TOKEN", CSRF),
                    "toastRegion", region,
                    "content", main), out);
        } finally {
            SecurityContextHolder.clearContext();
        }
        return out.toString();
    }

    private static OAuth2AuthenticationToken reader() {
        List<GrantedAuthority> authorities = List.of(new UserProfileAuthority(PROFILE));
        OidcIdToken token = new OidcIdToken("id", Instant.EPOCH, Instant.EPOCH.plusSeconds(1), Map.of("sub", "syn"));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, "sso");
    }

    private String renderToasts(final List<ToastViewModel> toasts) {
        StringOutput out = new StringOutput();
        templateEngine.render("codex/fragments/toasts.jte", Map.of("toasts", toasts), out);
        return out.toString();
    }

    private String renderSyncStatus(final SyncIndicator indicator) {
        StringOutput out = new StringOutput();
        templateEngine.render(SseNotificationBroadcaster.SYNC_STATUS_TEMPLATE, Map.of("indicator", indicator), out);
        return out.toString();
    }

    private static void awaitStreams(final List<OutputStream> streams, final int count) {
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        while (streams.size() < count && System.nanoTime() < deadline) {
            LockSupport.parkNanos(POLL_PARK_NANOS);
        }
        assertThat(streams).hasSizeGreaterThanOrEqualTo(count);
    }

    private static void pushEvent(
            final List<OutputStream> streams,
            final String eventName,
            final String eventId,
            final String html) throws IOException {
        StringBuilder frame = new StringBuilder();
        if (eventId != null) {
            frame.append("id:").append(eventId).append('\n');
        }
        frame.append("event:").append(eventName).append('\n');
        for (String line : html.split("\n", -1)) {
            frame.append("data:").append(line).append('\n');
        }
        frame.append('\n');
        byte[] bytes = frame.toString().getBytes(StandardCharsets.UTF_8);
        for (OutputStream stream : streams) {
            try {
                stream.write(bytes);
                stream.flush();
            } catch (IOException closedByReload) {
                streams.remove(stream);
            }
        }
    }

    private static void writeResponse(final HttpExchange exchange, final String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(HTTP_OK, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void registerClasspathAsset(
            final String route,
            final String classpathLocation,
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
                binary,
                "--headless=new",
                "--no-sandbox",
                "--disable-gpu",
                "--disable-dev-shm-usage",
                "--window-size=1280,900",
                "--user-data-dir=" + profileDir.toAbsolutePath(),
                "--remote-debugging-port=" + debugPort,
                targetUrl)
                .redirectErrorStream(true)
                .start();

        HttpClient client = HttpClient.newHttpClient();
        String wsUrl = pollPageDebuggerUrl(client, debugPort);
        return new CdpSession(client, URI.create(wsUrl));
    }

    @SuppressWarnings("unchecked")
    private static String pollPageDebuggerUrl(final HttpClient client, final int debugPort) throws Exception {
        URI listUri = URI.create("http://127.0.0.1:" + debugPort + "/json/list");
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        while (System.nanoTime() < deadline) {
            try {
                HttpResponse<String> res = client.send(
                        HttpRequest.newBuilder(listUri).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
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
            this.webSocket = client.newWebSocketBuilder()
                    .buildAsync(wsUri, new WebSocket.Listener() {
                        private final StringBuilder buffer = new StringBuilder();

                        @Override
                        public CompletableFuture<?> onText(
                                final WebSocket ws,
                                final CharSequence data,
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

        @SuppressWarnings("unchecked")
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
