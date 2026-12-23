/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Properties;

/**
 * Serves the fixture pages below {@code ui-fixture/} of the test class path on a free local port, and the files of the
 * npm WebJars on the test class path below {@code /webjars/<name>/<path>}, without their version, like the
 * applications do.
 */
final class FixtureServer implements AutoCloseable {
    private static final String WEBJARS = "/webjars/";
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "html", "text/html; charset=utf-8",
            "js", "text/javascript; charset=utf-8",
            "css", "text/css; charset=utf-8");

    private final HttpServer server;

    FixtureServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", FixtureServer::serve);
        server.start();
    }

    /**
     * @param page the file name of the fixture page, for example {@code fits.html}
     * @return the URL of the page
     */
    String url(String page) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/" + page;
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static void serve(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        try (exchange; InputStream page = FixtureServer.class.getResourceAsStream(resource(path))) {
            if (page == null) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            byte[] body = page.readAllBytes();
            String extension = path.substring(path.lastIndexOf('.') + 1);
            exchange.getResponseHeaders().set("Content-Type",
                    CONTENT_TYPES.getOrDefault(extension, "application/octet-stream"));
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    /**
     * @param path the path of the request, for example {@code /fits.html} or
     *             {@code /webjars/tom-select/dist/js/tom-select.complete.min.js}
     * @return the resource on the test class path; a WebJar path gets the version of the WebJar
     */
    private static String resource(String path) throws IOException {
        if (!path.startsWith(WEBJARS)) {
            return "/ui-fixture" + path;
        }
        int slash = path.indexOf('/', WEBJARS.length());
        if (slash < 0) {
            return "/ui-fixture/missing";
        }
        String name = path.substring(WEBJARS.length(), slash);
        Properties properties = new Properties();
        try (InputStream pom = FixtureServer.class.getResourceAsStream(
                "/META-INF/maven/org.webjars.npm/" + name + "/pom.properties")) {
            if (pom == null) {
                return "/ui-fixture/missing";
            }
            properties.load(pom);
        }
        return "/META-INF/resources/webjars/" + name + "/" + properties.getProperty("version")
                + path.substring(slash);
    }
}
