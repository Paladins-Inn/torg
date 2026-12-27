/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A message that returns through a queue of the subscription: a retry or a replay from the parking queue. */
class CloudEventConsumerReplayTest {
    private static final String QUEUE = "app.sample-sub";
    private static final Set<String> INTERNAL = Set.of(QUEUE, QUEUE + ".parked", QUEUE + ".dlq", QUEUE + ".retry.1");
    private static final SampleCreatedV1 EVENT = new SampleCreatedV1(UUID.randomUUID(), "Thing");

    private final CloudEventTypeRegistry registry = new CloudEventTypeRegistry(List.of(SampleCreatedV1.class));
    private final JsonMapper json = JsonMapper.builder().build();
    private final CloudEventMapper mapper = new CloudEventMapper(json, registry, "/sample", Clock.systemUTC(),
            UUID::randomUUID);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<Object> published = new ArrayList<>();
    private final CloudEventConsumer consumer = new CloudEventConsumer("sample-sub", DeliveryMode.GROUP,
            List.of(new RoutingKeyPattern("sample.thing.*")), mapper, registry, List.of(), List.of(), published::add,
            meters, INTERNAL);

    private Message<byte[]> replayed(final String routingKey) {
        return MessageBuilder.fromMessage(mapper.toMessage(EVENT)).setHeader("amqp_receivedRoutingKey", routingKey)
                .build();
    }

    @Test
    void deliversAMessageThatAShovelMovedFromTheParkingQueueToTheQueue() {
        consumer.accept(replayed(QUEUE));

        assertThat(published).containsExactly(EVENT);
    }

    @Test
    void deliversARetriedMessage() {
        consumer.accept(MessageBuilder.fromMessage(replayed(QUEUE + ".retry.1")).setHeader("torg-retry-count", 1)
                .build());

        assertThat(published).containsExactly(EVENT);
    }

    @Test
    void rejectsAReplayedMessageWithoutTheOriginalRoutingKeySoThatItIsNotLost() {
        Message<byte[]> noKey = MessageBuilder.fromMessage(replayed(QUEUE)).removeHeader("torg-routing-key").build();

        assertThatThrownBy(() -> consumer.accept(noKey)).isInstanceOf(EventDeliveryException.class)
                .hasNoCause().hasMessageContaining("original routing key is unknown");
        assertThat(published).isEmpty();
        assertThat(meters.get(CloudEventConsumer.METRIC).tag("outcome", "failed").counter().count()).isEqualTo(1);
    }

    @Test
    void stillChecksTheTypeAgainstTheOriginalRoutingKey() {
        Message<byte[]> forged = MessageBuilder.fromMessage(replayed(QUEUE))
                .setHeader("torg-routing-key", "sample.thing.other").build();

        consumer.accept(forged);

        assertThat(published).isEmpty();
        assertThat(meters.get(CloudEventConsumer.METRIC).tag("outcome", "filtered").counter().count()).isEqualTo(1);
    }

    @Test
    void stillFiltersByTheRoutingKeyPatternsOfTheSubscription() {
        Message<byte[]> other = MessageBuilder.fromMessage(replayed(QUEUE))
                .setHeader("torg-routing-key", "other.thing.updated").build();

        consumer.accept(other);

        assertThat(published).isEmpty();
    }
}
