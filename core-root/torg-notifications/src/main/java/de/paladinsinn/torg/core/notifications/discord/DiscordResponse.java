/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;

/**
 * The answer of the Discord API to one request.
 *
 * @param status     the HTTP status, {@link #UNREACHABLE} if the API did not answer
 * @param body       the JSON body as a map, empty if there is none
 * @param retryAfter the wait of a {@code 429} answer, else {@link Duration#ZERO}
 */
public record DiscordResponse(int status, Map<String, Object> body, Duration retryAfter) {
    /** The status of a request that got no answer (connection error or timeout). */
    public static final int UNREACHABLE = -1;

    public DiscordResponse {
        // Discord bodies contain null values, which Map.copyOf does not accept.
        body = body == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(body));
    }

    /** @return whether the request succeeded */
    public boolean ok() {
        return status >= HttpStatus.OK.value() && status < HttpStatus.MULTIPLE_CHOICES.value();
    }

    /** @return the string value of a field of a nested object, such as {@code guild.id} */
    public Optional<String> field(String object, String name) {
        return body.get(object) instanceof Map<?, ?> nested
                ? Optional.ofNullable(nested.get(name)).map(Object::toString) : Optional.empty();
    }

    /** @return the string value of a top-level field */
    public Optional<String> field(String name) {
        return Optional.ofNullable(body.get(name)).map(Object::toString);
    }
}
