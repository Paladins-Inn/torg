/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.cloudevents;

import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A retried or replayed message returns to its queue with the name of a queue of the subscription as received routing
 * key; the original routing key stays in the header {@code torg-routing-key} (ADR-003, dead letter handling).
 */
class CloudEventMapperRetryTest {
    private static final Set<String> INTERNAL = Set.of("app.queue", "app.queue.parked");

    private final CloudEventMapper mapper = new CloudEventMapper(JsonMapper.builder().build(),
            new CloudEventTypeRegistry(List.of(SampleCreatedV1.class)), "/sample", Clock.systemUTC(), UUID::randomUUID);

    private MessageBuilder<byte[]> message() {
        return MessageBuilder.withPayload(new byte[0]).setHeader("ce-specversion", "1.0").setHeader("ce-id", "1")
                .setHeader("ce-source", "/sample").setHeader("ce-type", "t")
                .setHeader("amqp_receivedRoutingKey", "app.queue");
    }

    private String routingKey(final MessageHeaders headers) {
        return mapper.attributes(headers, INTERNAL).orElseThrow().routingKey();
    }

    @Test
    void prefersTheOriginalRoutingKeyIfTheMessageCameThroughAQueueOfTheSubscription() {
        assertThat(routingKey(message().setHeader("torg-routing-key", "sample.thing.created").build().getHeaders()))
                .isEqualTo("sample.thing.created");
        assertThat(routingKey(message().setHeader("amqp_receivedRoutingKey", "app.queue.parked")
                .setHeader("torg-routing-key", "sample.thing.created").build().getHeaders()))
                .isEqualTo("sample.thing.created");
    }

    @Test
    void keepsTheReceivedRoutingKeyOfAMessageThatCameFromTheExchange() {
        assertThat(routingKey(message().setHeader("amqp_receivedRoutingKey", "sample.thing.updated")
                .setHeader("torg-routing-key", "sample.thing.created").build().getHeaders()))
                .isEqualTo("sample.thing.updated");
    }

    @Test
    void ignoresTheHeaderWithoutTheNamesOfTheQueues() {
        assertThat(mapper.attributes(message().setHeader("torg-routing-key", "sample.thing.created").build()
                .getHeaders()).orElseThrow().routingKey()).isEqualTo("app.queue");
    }

    @Test
    void ignoresARetryCountThatIsNoQueueName() {
        assertThat(mapper.attributes(message().setHeader("amqp_receivedRoutingKey", "sample.thing.updated")
                .setHeader("torg-retry-count", 2).setHeader("torg-routing-key", "sample.thing.created").build()
                .getHeaders(), INTERNAL).orElseThrow().routingKey()).isEqualTo("sample.thing.updated");
    }

    @Test
    void returnsTheQueueNameIfTheOriginalRoutingKeyIsMissing() {
        assertThat(routingKey(message().build().getHeaders())).isEqualTo("app.queue");
    }

    @Test
    void fallsBackToTheOriginalRoutingKeyWithoutAReceivedOne() {
        assertThat(routingKey(message().removeHeader("amqp_receivedRoutingKey")
                .setHeader("torg-routing-key", "sample.thing.created").build().getHeaders()))
                .isEqualTo("sample.thing.created");
    }
}
