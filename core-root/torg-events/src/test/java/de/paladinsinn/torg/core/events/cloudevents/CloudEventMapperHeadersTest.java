/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.cloudevents;

import de.paladinsinn.torg.core.events.api.CloudEventMessageHeaders;
import de.paladinsinn.torg.core.events.api.CloudEventTimeToLive;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.messaging.Message;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The time to live and the additional headers of an event. */
class CloudEventMapperHeadersTest {
    private static final UUID EVENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T10:15:30Z"), ZoneOffset.UTC);

    private final CloudEventMapper mapper = new CloudEventMapper(JsonMapper.builder().build(),
            new CloudEventTypeRegistry(List.of(Expiring.class)), "/sample", CLOCK, () -> EVENT_ID);

    @Test
    void writesTheTimeToLiveInMillisecondsAndTheAdditionalHeaders() {
        Message<byte[]> message = mapper.toMessage(new Expiring("Thing", Duration.ofHours(24),
                Map.of("ce-catalogarea", "race", "Other-Header", "value")));

        assertThat(message.getHeaders())
                .containsEntry("torg-expiration", "86400000")
                .containsEntry("ce-catalogarea", "race")
                .containsEntry("Other-Header", "value")
                .containsEntry("ce-id", EVENT_ID.toString())
                .containsEntry("ce-type", "de.paladinsinn.torg.sample.thing.expiring.v1")
                .containsEntry("torg-routing-key", "sample.thing.expiring");
        assertThat(new String(message.getPayload(), StandardCharsets.UTF_8)).isEqualTo("{\"name\":\"Thing\"}");
    }

    @Test
    void roundsTheTimeToLiveDownToMilliseconds() {
        assertThat(mapper.toMessage(new Expiring("x", Duration.ofNanos(1_999_999), null)).getHeaders())
                .containsEntry("torg-expiration", "1");
    }

    @Test
    void writesNeitherWithoutATimeToLiveOrHeaders() {
        Message<byte[]> message = mapper.toMessage(new Expiring("x", null, null));
        Message<byte[]> empty = mapper.toMessage(new Expiring("x", null, Map.of()));

        assertThat(message.getHeaders()).doesNotContainKeys("torg-expiration", "ce-catalogarea").hasSize(9);
        assertThat(empty.getHeaders()).hasSize(9);
    }

    @Test
    void refusesATimeToLiveBelowOneMillisecond() {
        for (Duration duration : List.of(Duration.ZERO, Duration.ofNanos(999_999), Duration.ofMillis(-5))) {
            assertThatThrownBy(() -> mapper.toMessage(new Expiring("x", duration, null)))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("one millisecond");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"ce-specversion", "ce-id", "CE-ID", "ce-source", "ce-type", "ce-subject", "ce-time",
            "contentType", "CONTENTTYPE", "id", "timestamp", "torg-routing-key", "torg-retry-count", "Torg-x",
            "amqp_expiration", "AMQP_receivedRoutingKey", "scst_partition", "x-death", "X-Exception-Fqcn"})
    void refusesReservedHeaderNames(final String name) {
        assertThatThrownBy(() -> mapper.toMessage(new Expiring("x", null, Map.of(name, "v"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reserved");
    }

    @Test
    void refusesHeadersWithoutNameOrValue() {
        Map<String, String> noName = new HashMap<>();
        noName.put(null, "v");
        Map<String, String> noValue = new HashMap<>();
        noValue.put("ce-catalogarea", null);

        assertThatThrownBy(() -> mapper.toMessage(new Expiring("x", null, noName)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        assertThatThrownBy(() -> mapper.toMessage(new Expiring("x", null, Map.of(" ", "v"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        assertThatThrownBy(() -> mapper.toMessage(new Expiring("x", null, noValue)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no value");
    }

    @Test
    void keepsTheMethodsOfTheInterfacesOutOfTheData() {
        String json = JsonMapper.builder().build().writeValueAsString(
                new Plain("Thing"));

        assertThat(json).isEqualTo("{\"name\":\"Thing\"}");
    }

    /** An event with a time to live and headers that are no part of its data. */
    @CloudEventType(value = "de.paladinsinn.torg.sample.thing.expiring.v1", routingKey = "sample.thing.expiring")
    static final class Expiring implements CloudEventTimeToLive, CloudEventMessageHeaders {
        private final String name;
        private final Duration ttl;
        private final Map<String, String> headers;

        Expiring(final String name, final Duration ttl, final Map<String, String> headers) {
            this.name = name;
            this.ttl = ttl;
            this.headers = headers;
        }

        public String getName() {
            return name;
        }

        @Override
        public Duration timeToLive() {
            return ttl;
        }

        @Override
        public Map<String, String> messageHeaders() {
            return headers;
        }
    }

    /** A record that implements both interfaces with fixed values. */
    record Plain(String name) implements CloudEventTimeToLive, CloudEventMessageHeaders {
        @Override
        public Duration timeToLive() {
            return Duration.ofSeconds(1);
        }

        @Override
        public Map<String, String> messageHeaders() {
            return Map.of("ce-catalogarea", "race");
        }
    }
}
