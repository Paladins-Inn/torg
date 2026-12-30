/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.it;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A minimal MCP client of the tests: it posts JSON-RPC requests of the streamable HTTP transport.
 *
 * @param base the base URL of the application.
 */
record McpHttp(String base) {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    /**
     * @param path    the path.
     * @param method  the JSON-RPC method.
     * @param params  the parameters.
     * @param headers pairs of header names and values.
     * @return the response.
     */
    HttpResponse<String> rpc(final String path, final String method, final Map<String, Object> params,
                             final String... headers) {
        String body = JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", method, "params", params));
        List<String> all = new ArrayList<>(List.of("Content-Type", "application/json",
                "Accept", "application/json, text/event-stream"));
        all.addAll(List.of(headers));
        return send(HttpRequest.newBuilder(URI.create(base + path)).headers(all.toArray(String[]::new))
                .POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    /**
     * @param path    the path.
     * @param tool    the name of the tool.
     * @param args    the arguments of the tool.
     * @param headers pairs of header names and values.
     * @return the result of the tool call.
     */
    JsonNode call(final String path, final String tool, final Map<String, Object> args, final String... headers) {
        HttpResponse<String> response = rpc(path, "tools/call", Map.of("name", tool, "arguments", args), headers);
        if (response.statusCode() != 200) {
            throw new IllegalStateException("status " + response.statusCode() + ": " + response.body());
        }
        return JSON.readTree(response.body()).get("result");
    }

    /**
     * @param path    the path.
     * @param headers pairs of header names and values.
     * @return the names of the listed tools.
     */
    List<String> toolNames(final String path, final String... headers) {
        HttpResponse<String> response = rpc(path, "tools/list", Map.of(), headers);
        if (response.statusCode() != 200) {
            throw new IllegalStateException("status " + response.statusCode() + ": " + response.body());
        }
        List<String> names = new ArrayList<>();
        JSON.readTree(response.body()).get("result").get("tools").forEach(tool -> names.add(tool.get("name").asString()));
        return names;
    }

    /**
     * @param path the path.
     * @return the response of a GET request.
     */
    HttpResponse<String> get(final String path) {
        return send(HttpRequest.newBuilder(URI.create(base + path)).GET().build());
    }

    /**
     * @param body a JSON text.
     * @return its tree.
     */
    static JsonNode json(final String body) {
        return JSON.readTree(body);
    }

    private static HttpResponse<String> send(final HttpRequest request) {
        try {
            return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }
}
