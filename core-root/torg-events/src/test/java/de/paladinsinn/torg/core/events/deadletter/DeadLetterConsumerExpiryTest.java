/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.rabbitmq.client.Channel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/** The dead letter consumer drops messages that expired in the queue of the subscription and retries all others. */
class DeadLetterConsumerExpiryTest {
    private static final String PERSONAL = "Jane Example 1984-05-06";
    private static final String QUEUE = "app.sub";
    private static final Duration WAIT = Duration.ofSeconds(1);
    private static final DeadLetterRoute ROUTE = new DeadLetterRoute("sub", QUEUE + ".retry", QUEUE + ".retry.", 3,
            QUEUE + ".parked", WAIT, WAIT, QUEUE);

    private final Channel channel = mock(Channel.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<String> routingKeys = new ArrayList<>();
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(DeadLetterConsumer.class);
    private final ConfirmedPublisher publisher =
            (exchange, routingKey, contentType, headers, body) -> routingKeys.add(routingKey);

    @BeforeEach
    void captureLog() {
        logger.setLevel(Level.DEBUG);
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void releaseLog() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void acknowledgesCountsAndDropsAMessageThatExpiredInTheQueueOfTheSubscription() throws IOException {
        consumer(ROUTE).accept(message(List.of(death("expired", QUEUE), death("expired", QUEUE + ".retry.1"))));

        assertThat(routingKeys).isEmpty();
        verify(channel).basicAck(7L, false);
        verifyNoMoreInteractions(channel);
        assertThat(meters.get(DeadLetterConsumer.EXPIRED).tag("subscription", "sub").counter().count())
                .isEqualTo(1);
        assertThat(meters.find(DeadLetterConsumer.RETRIED).counter()).isNull();
        assertThat(meters.find(DeadLetterConsumer.PARKED).counter()).isNull();
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(keyValues(event)).containsEntry("subscription", "sub").containsEntry("eventId", "id-1")
                    .containsEntry("deathReason", "expired").containsEntry("deathQueue", QUEUE);
            assertThat(event.getFormattedMessage() + keyValues(event)).doesNotContain("Jane");
        });
    }

    @Test
    void dropsAnExpiredMessageEvenAfterTheLastRetry() {
        consumer(ROUTE).accept(MessageBuilder.fromMessage(message(List.of("junk", death("expired", QUEUE))))
                .setHeader("torg-retry-count", 3).build());

        assertThat(routingKeys).isEmpty();
        assertThat(meters.get(DeadLetterConsumer.EXPIRED).counter().count()).isEqualTo(1);
    }

    @Test
    void retriesAMessageWhoseNewestDeathIsAnExpiryInARetryQueue() {
        consumer(ROUTE).accept(message(List.of(death("expired", QUEUE + ".retry.1"), death("expired", QUEUE))));

        assertThat(routingKeys).containsExactly(QUEUE + ".retry.1");
        assertThat(meters.find(DeadLetterConsumer.EXPIRED).counter()).isNull();
    }

    @Test
    void retriesAMessageWhoseNewestDeathIsARejection() {
        consumer(ROUTE).accept(message(List.of(death("rejected", QUEUE), death("expired", QUEUE))));

        assertThat(routingKeys).containsExactly(QUEUE + ".retry.1");
        assertThat(meters.find(DeadLetterConsumer.EXPIRED).counter()).isNull();
    }

    @Test
    void retriesWithoutAUsableDeathHeader() {
        consumer(ROUTE).accept(message(null));
        consumer(ROUTE).accept(MessageBuilder.fromMessage(message(null)).setHeader("x-death", "expired").build());
        consumer(ROUTE).accept(message(List.of("junk")));

        assertThat(routingKeys).containsExactly(QUEUE + ".retry.1", QUEUE + ".retry.1", QUEUE + ".retry.1");
        assertThat(meters.find(DeadLetterConsumer.EXPIRED).counter()).isNull();
    }

    @Test
    void retriesAnExpiredMessageIfTheRouteDoesNotKnowTheQueue() {
        DeadLetterRoute unknownQueue = new DeadLetterRoute("sub", QUEUE + ".retry", QUEUE + ".retry.", 3,
                QUEUE + ".parked", WAIT, WAIT);

        consumer(unknownQueue).accept(message(List.of(death("expired", QUEUE))));

        assertThat(unknownQueue.queue()).isNull();
        assertThat(routingKeys).containsExactly(QUEUE + ".retry.1");
    }

    private DeadLetterConsumer consumer(final DeadLetterRoute route) {
        return new DeadLetterConsumer(route, publisher, List.of(), meters, duration -> { });
    }

    private Message<byte[]> message(final List<?> deaths) {
        MessageBuilder<byte[]> builder = MessageBuilder.withPayload(PERSONAL.getBytes(StandardCharsets.UTF_8))
                .copyHeaders(Map.of("ce-specversion", "1.0", "ce-id", "id-1", "ce-type", "sample.type",
                        "ce-source", "/sample", "torg-routing-key", "sample.thing.created",
                        AmqpHeaders.CHANNEL, channel, AmqpHeaders.DELIVERY_TAG, 7L));
        if (deaths != null) {
            builder.setHeader("x-death", deaths);
        }
        return builder.build();
    }

    private static Map<String, Object> death(final String reason, final String queue) {
        return Map.of("reason", reason, "queue", queue, "count", 1L);
    }

    private static Map<String, Object> keyValues(final ILoggingEvent event) {
        Map<String, Object> map = new HashMap<>();
        for (KeyValuePair pair : event.getKeyValuePairs()) {
            map.put(pair.key, pair.value);
        }
        return map;
    }
}
