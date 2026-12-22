/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

/**
 * The client of the Discord bot REST API {@code /api/v10} (D2, ADR-055) on {@link RestClient}, without a Discord
 * library and without a gateway connection. The {@code RestClient} carries the base URL and the {@code Authorization}
 * header with the bot token; this class never logs a token, a body, or an id.
 */
public class DiscordClient {
    private static final int MILLIS_PER_SECOND = 1000;
    /** The wait of a {@code 429} answer without {@code retry_after} and {@code Retry-After}. */
    static final Duration DEFAULT_RETRY_AFTER = Duration.ofSeconds(1);

    /** The user agent that Discord asks bots to send. */
    static final String USER_AGENT = "DiscordBot (https://github.com/Paladins-Inn/torg, 1)";

    private final RestClient rest;

    /** @param rest the client with the base URL (for example {@code https://discord.com/api/v10}) and the token */
    public DiscordClient(RestClient rest) {
        this.rest = rest;
    }

    /**
     * @param builder the {@code RestClient.Builder} of the application (observations) or a new one
     * @param baseUrl the API base URL, such as {@code https://discord.com/api/v10}
     * @param token   the bot token; it goes only into the {@code Authorization} header
     * @param timeout the connect and read timeout
     * @return the client for the Discord API
     */
    public static RestClient restClient(RestClient.Builder builder, String baseUrl, String token, Duration timeout) {
        // HTTP/1.1: no h2c upgrade on plain HTTP (WireMock); the Discord API answers HTTP/1.1 requests.
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout).build());
        factory.setReadTimeout(timeout);
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bot " + token)
                .defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT)
                .build();
    }

    /** Opens the DM channel with a user: {@code POST /users/@me/channels}. */
    public DiscordResponse openDirectMessage(String userId) {
        return call(HttpMethod.POST, "/users/@me/channels", Map.of("recipient_id", userId));
    }

    /** Sends a message to a channel: {@code POST /channels/{id}/messages}. */
    public DiscordResponse sendMessage(String channelId, Map<String, Object> message) {
        return call(HttpMethod.POST, "/channels/" + channelId + "/messages", message);
    }

    /** Creates an invitation: {@code POST /channels/{id}/invites}. */
    public DiscordResponse createInvite(String channelId, Map<String, Object> invite) {
        return call(HttpMethod.POST, "/channels/" + channelId + "/invites", invite);
    }

    /** Reads an invitation with its server and channel: {@code GET /invites/{code}}. */
    public DiscordResponse getInvite(String code) {
        return call(HttpMethod.GET, "/invites/{code}", null, code);
    }

    /** Revokes an invitation: {@code DELETE /invites/{code}}. */
    public DiscordResponse deleteInvite(String code) {
        return call(HttpMethod.DELETE, "/invites/{code}", null, code);
    }

    @SuppressWarnings("unchecked")
    private DiscordResponse call(HttpMethod method, String path, Map<String, Object> body, Object... variables) {
        var request = rest.method(method).uri(path, variables).accept(MediaType.APPLICATION_JSON);
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        try {
            return request.exchange((ignored, response) -> {
                var status = response.getStatusCode().value();
                Map<String, Object> json;
                try {
                    json = response.bodyTo(Map.class);
                } catch (RestClientException notJson) {
                    json = Map.of();
                }
                var wait = status == HttpStatus.TOO_MANY_REQUESTS.value() ? retryAfter(json, response.getHeaders()) : Duration.ZERO;
                return new DiscordResponse(status, json, wait);
            });
        } catch (ResourceAccessException unreachable) {
            return new DiscordResponse(DiscordResponse.UNREACHABLE, Map.of(), Duration.ZERO);
        }
    }

    /** @return the wait from {@code retry_after} (seconds, body) or {@code Retry-After} (seconds, header) */
    static Duration retryAfter(Map<String, Object> json, HttpHeaders headers) {
        var value = json != null && json.get("retry_after") != null
                ? json.get("retry_after").toString() : headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (value == null) {
            return DEFAULT_RETRY_AFTER;
        }
        try {
            return Duration.ofMillis(Math.max(0L, Math.round(Double.parseDouble(value) * MILLIS_PER_SECOND)));
        } catch (NumberFormatException invalid) {
            return DEFAULT_RETRY_AFTER;
        }
    }
}
