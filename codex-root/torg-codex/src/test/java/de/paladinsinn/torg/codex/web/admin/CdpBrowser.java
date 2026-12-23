/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Minimal headless Chrome/Chromium DevTools client for the editorial browser tests, following the CDP pattern of
 * {@code PublicationContentTilesBrowserTest}.
 */
final class CdpBrowser implements AutoCloseable {
    private static final int TIMEOUT_SECONDS = 20;
    private static final long POLL_NANOS = Duration.ofMillis(25).toNanos();
    private final Process process;
    private final Path profile;
    private final WebSocket socket;
    private final AtomicInteger nextId = new AtomicInteger(1);
    private final Map<Integer, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    private final StringBuilder buffer = new StringBuilder();
    private final Pattern idPattern = Pattern.compile("\"id\"\\s*:\\s*(\\d+)");
    private final Pattern valuePattern = Pattern.compile("\"value\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*+)\"");

    private CdpBrowser(Process process, Path profile, String webSocketUrl) throws Exception {
        this.process = process;
        this.profile = profile;
        CountDownLatch opened = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        socket = HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(URI.create(webSocketUrl), new WebSocket.Listener() {
            @Override
            public void onOpen(WebSocket ws) {
                opened.countDown();
                ws.request(1);
            }

            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                buffer.append(data);
                if (last) {
                    String message = buffer.toString();
                    buffer.setLength(0);
                    Matcher matcher = idPattern.matcher(message);
                    if (message.startsWith("{\"id\"") && matcher.find()) {
                        var future = pending.remove(Integer.parseInt(matcher.group(1)));
                        if (future != null) {
                            future.complete(message);
                        }
                    }
                }
                ws.request(1);
                return null;
            }

            @Override
            public void onError(WebSocket ws, Throwable failure) {
                error.set(failure);
                opened.countDown();
            }
        }).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        opened.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (error.get() != null) {
            throw new IllegalStateException("CDP connection error", error.get());
        }
    }

    static String findChrome() {
        for (String candidate : List.of("google-chrome", "chromium", "chromium-browser")) {
            try {
                Process which = new ProcessBuilder("which", candidate).start();
                if (which.waitFor(2, TimeUnit.SECONDS) && which.exitValue() == 0) {
                    return candidate;
                }
            } catch (IOException | InterruptedException ignored) {
                // Try the next candidate.
            }
        }
        return null;
    }

    static CdpBrowser launch(String chrome, String url) throws Exception {
        int port;
        try (var probe = new java.net.ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        Path profiles = Files.createDirectories(Path.of("target", "chrome-profiles"));
        Path profile = Files.createTempDirectory(profiles, "editorial-");
        Process process = new ProcessBuilder(chrome, "--headless=new", "--no-sandbox", "--disable-gpu",
                "--disable-extensions", "--remote-debugging-port=" + port,
                "--user-data-dir=" + profile.toAbsolutePath(), url).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        return new CdpBrowser(process, profile, pageSocket(port));
    }

    private static String pageSocket(int port) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        Pattern ws = Pattern.compile("\"type\"\\s*:\\s*\"page\"[\\s\\S]*?\"webSocketDebuggerUrl\"\\s*:\\s*\"([^\"]+)\"");
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        while (System.nanoTime() < deadline) {
            try {
                var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/list"))
                        .GET().build(), HttpResponse.BodyHandlers.ofString());
                Matcher matcher = ws.matcher(response.body());
                if (matcher.find()) {
                    return matcher.group(1);
                }
            } catch (IOException ignored) {
                // Chrome is still starting.
            }
            LockSupport.parkNanos(POLL_NANOS);
        }
        throw new IllegalStateException("Chrome DevTools endpoint not ready on port " + port);
    }

    /** Evaluates a JavaScript expression and returns its string value. */
    String eval(String js) {
        int id = nextId.getAndIncrement();
        String response = send(id, "{\"id\":" + id + ",\"method\":\"Runtime.evaluate\",\"params\":{\"expression\":"
                + quote("String(" + js + ")") + ",\"returnByValue\":true,\"awaitPromise\":true}}");
        Matcher matcher = valuePattern.matcher(response);
        if (!matcher.find()) {
            throw new IllegalStateException("Unexpected CDP response: " + response);
        }
        return unquote(matcher.group(1));
    }

    /** Sends a raw DevTools command, for example to disable page scripts. */
    void command(String method, String params) {
        int id = nextId.getAndIncrement();
        send(id, "{\"id\":" + id + ",\"method\":\"" + method + "\",\"params\":" + params + "}");
    }

    void navigate(String url) {
        command("Page.navigate", "{\"url\":" + quote(url) + "}");
    }

    void await(String expression) {
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        String last = "";
        while (System.nanoTime() < deadline) {
            try {
                if ("true".equals(eval("Boolean(" + expression + ")"))) {
                    return;
                }
                last = eval("location.href + ' | ' + document.readyState + ' | ' + "
                        + "(document.body ? document.body.innerText.slice(0, 200) : '')");
            } catch (RuntimeException ignored) {
                // The page may be navigating.
            }
            LockSupport.parkNanos(POLL_NANOS);
        }
        throw new AssertionError("Timed out waiting for " + expression + " (last=" + last + ")");
    }

    private String send(int id, String payload) {
        var future = new CompletableFuture<String>();
        pending.put(id, future);
        socket.sendText(payload, true);
        try {
            return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            pending.remove(id);
            throw new IllegalStateException("CDP command timed out: " + payload, ex);
        }
    }

    private static String quote(String value) {
        var out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static String unquote(String value) {
        var out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 == value.length()) {
                out.append(c);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'u' -> {
                    out.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
                    i += 4;
                }
                default -> out.append(next);
            }
        }
        return out.toString();
    }

    @Override
    public void close() throws IOException {
        try {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(2, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            socket.abort();
        }
        // Chrome starts child processes (zygote, renderer, network service) that still write to the profile for a
        // moment. The list is taken before the main process stops, because orphaned children are no descendants.
        List<ProcessHandle> processes = Stream.concat(process.descendants(), Stream.of(process.toHandle())).toList();
        processes.forEach(ProcessHandle::destroyForcibly);
        for (ProcessHandle handle : processes) {
            try {
                handle.onExit().get(5, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            } catch (ExecutionException | TimeoutException ignored) {
                // Best effort: the profile is deleted anyway.
            }
        }
        deleteProfile();
    }

    /** Deletes the profile, best effort; a file that disappears during the walk is no error. */
    private void deleteProfile() throws IOException {
        Files.walkFileTree(profile, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                file.toFile().delete();
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
                if (failure instanceof NoSuchFileException) {
                    return FileVisitResult.CONTINUE;
                }
                throw failure;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
                if (failure != null && !(failure instanceof NoSuchFileException)) {
                    throw failure;
                }
                directory.toFile().delete();
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
