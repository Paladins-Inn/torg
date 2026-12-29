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
import de.paladinsinn.torg.core.events.consumer.ConsumerContextGuard;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.MimeTypeUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class DeadLetterConsumerTest {
    private static final String PERSONAL = "Jane Example 1984-05-06";
    private static final String QUEUE = "app.sub";
    private static final DeadLetterRoute ROUTE = new DeadLetterRoute("sub", QUEUE + ".retry", QUEUE + ".retry.", 3,
            QUEUE + ".parked", Duration.ofSeconds(7), Duration.ofSeconds(1));

    private final Channel channel = mock(Channel.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<Publication> publications = new ArrayList<>();
    private final List<Duration> pauses = new ArrayList<>();
    private final List<Object> contexts = new ArrayList<>();
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(DeadLetterConsumer.class);
    private RuntimeException failure;
    private String failingRoutingKey;

    private final ConfirmedPublisher publisher = (exchange, routingKey, contentType, headers, body) -> {
        contexts.add(SecurityContextHolder.getContext().getAuthentication());
        if (failure != null && (failingRoutingKey == null || failingRoutingKey.equals(routingKey))) {
            throw failure;
        }
        publications.add(new Publication(exchange, routingKey, contentType, headers, body));
    };
    private final ConsumerContextGuard guard = SecurityContextHolder::clearContext;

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
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void sendsAMessageBelowTheLastRetryToTheNextRetryQueueAndAcknowledgesIt(final int count) throws IOException {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("leaked", "x"));

        consumer().accept(message(count == 0 ? null : count));

        assertThat(publications).hasSize(1);
        Publication publication = publications.getFirst();
        assertThat(publication.exchange()).isEqualTo(QUEUE + ".retry");
        assertThat(publication.routingKey()).isEqualTo(QUEUE + ".retry." + (count + 1));
        assertThat(publication.headers()).containsEntry("torg-retry-count", count + 1);
        verify(channel).basicAck(7L, false);
        verifyNoMoreInteractions(channel);
        assertThat(meters.get(DeadLetterConsumer.RETRIED).tag("subscription", "sub")
                .tag("attempt", String.valueOf(count + 1)).counter().count()).isEqualTo(1);
        assertThat(meters.find(DeadLetterConsumer.PARKED).counter()).isNull();
        assertThat(meters.find(DeadLetterConsumer.DROPPED).counter()).isNull();
        assertThat(contexts).containsOnly((Object) null);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void republishesTheBodyAndTheApplicationHeadersUnchangedAndDropsTheBrokerHeaders() {
        Message<byte[]> message = MessageBuilder.withPayload(PERSONAL.getBytes(StandardCharsets.UTF_8))
                .copyHeaders(baseHeaders())
                .setHeader("torg-retry-count", "1")
                .setHeader("contentType", MimeTypeUtils.APPLICATION_JSON)
                .setHeader("x-custom", 42L)
                .setHeader("flag", true)
                .setHeader("blob", new byte[] {1, 2})
                .setHeader("date", new Date())
                .setHeader("x-death", List.of(Map.of("reason", "rejected", "queue", "app.sub")))
                .setHeader("x-first-death-reason", "rejected")
                .setHeader("x-last-death-queue", "app.sub")
                .setHeader("amqp_redelivered", false)
                .setHeader("scst_x", "y")
                .setHeader("sourceData", new Object())
                .setHeader("spring_json_header_types", "{}")
                .build();

        consumer().accept(message);

        Publication publication = publications.getFirst();
        assertThat(publication.body()).isEqualTo(PERSONAL.getBytes(StandardCharsets.UTF_8));
        assertThat(publication.contentType()).isEqualTo("application/json");
        assertThat(publication.headers())
                .containsEntry("ce-id", "id-1").containsEntry("ce-type", "sample.type")
                .containsEntry("ce-subject", "subject-1").containsEntry("ce-source", "/sample")
                .containsEntry("torg-routing-key", "sample.thing.created")
                .containsEntry("x-custom", 42L).containsEntry("flag", true)
                .containsEntry("torg-retry-count", 2)
                .containsKey("blob")
                .doesNotContainKeys("x-death", "x-first-death-reason", "x-last-death-queue", "amqp_redelivered",
                        "scst_x", "sourceData", "spring_json_header_types", "id", "timestamp", "contentType",
                        "date", AmqpHeaders.CHANNEL, AmqpHeaders.DELIVERY_TAG);
    }

    @Test
    void republishesWithoutContentTypeIfTheMessageHasNone() {
        consumer().accept(MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader("contentType").build());

        assertThat(publications.getFirst().contentType()).isNull();
    }

    @Test
    void takesTheOriginalRoutingKeyFromTheRejectionIfTheHeaderIsMissing() {
        Message<byte[]> message = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader("torg-routing-key")
                .setHeader("x-death", List.of(
                        Map.of("reason", "expired", "queue", "app.sub.retry.1", "routing-keys", List.of("x")),
                        Map.of("reason", "rejected", "queue", "app.sub", "routing-keys", List.of("sample.a.b"))))
                .build();

        consumer().accept(message);

        assertThat(publications.getFirst().headers()).containsEntry("torg-routing-key", "sample.a.b");
        assertThat(keyValues(appender.list.getFirst())).containsEntry("routingKey", "sample.a.b")
                .containsEntry("deathReason", "rejected").containsEntry("deathQueue", "app.sub");
    }

    @Test
    void usesTheFirstDeathIfNoneIsARejectionAndIgnoresEntriesThatAreNoMaps() {
        Message<byte[]> message = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader("torg-routing-key")
                .setHeader(AmqpHeaders.RECEIVED_ROUTING_KEY, "app.sub.dlq")
                .setHeader("x-death", List.of("junk", Map.of("reason", "expired", "queue", "q1"),
                        Map.of("reason", "expired", "queue", "q2", "routing-keys", List.of())))
                .build();

        consumer().accept(message);

        assertThat(publications.getFirst().headers()).doesNotContainKey("torg-routing-key");
        assertThat(keyValues(appender.list.getFirst())).containsEntry("routingKey", "app.sub.dlq")
                .containsEntry("deathReason", "expired").containsEntry("deathQueue", "q1");
    }

    @Test
    void ignoresBlankValuesAndEmptyRoutingKeysOfTheRejection() {
        Message<byte[]> message = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader("torg-routing-key").setHeader("ce-subject", "  ")
                .setHeader("x-death", List.of(Map.of("reason", "rejected", "routing-keys", List.of()))).build();

        consumer().accept(message);

        assertThat(publications.getFirst().headers()).doesNotContainKey("torg-routing-key");
        assertThat(keyValues(appender.list.getFirst())).containsEntry("eventSubject", null);
    }

    @Test
    void toleratesAMissingOrUnusableDeathHeader() {
        Message<byte[]> noRoutingKey = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader("torg-routing-key").setHeader("x-death", "not a list").build();

        consumer().accept(noRoutingKey);

        assertThat(publications.getFirst().headers()).doesNotContainKey("torg-routing-key");
        assertThat(keyValues(appender.list.getFirst())).containsEntry("routingKey", null)
                .containsEntry("deathReason", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"nonsense", "-4", " "})
    void treatsAnInvalidOrNegativeCountAsZero(final String count) {
        consumer().accept(MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .setHeader("torg-retry-count", count).build());

        assertThat(publications.getFirst().routingKey()).isEqualTo(QUEUE + ".retry.1");
    }

    @Test
    void treatsACountAboveTheIntegerRangeAsTheLastRetry() {
        consumer().accept(MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .setHeader("torg-retry-count", Long.MAX_VALUE).build());

        assertThat(publications.getFirst().routingKey()).isEqualTo(QUEUE + ".parked");
        assertThat(publications.getFirst().headers()).doesNotContainKey("torg-retry-count");
    }

    @Test
    void parksAMessageAfterTheLastRetryLogsItsMetadataOnlyAndAcknowledgesIt() throws IOException {
        consumer().accept(MessageBuilder.withPayload(PERSONAL.getBytes(StandardCharsets.UTF_8))
                .copyHeaders(baseHeaders()).setHeader("torg-retry-count", 3)
                .setHeader("x-exception-fqcn", "org.example.FailureException")
                .setHeader("x-death", List.of(Map.of("reason", "rejected", "queue", "app.sub")))
                .build());

        Publication publication = publications.getFirst();
        assertThat(publication.exchange()).isEqualTo(QUEUE + ".retry");
        assertThat(publication.routingKey()).isEqualTo(QUEUE + ".parked");
        assertThat(publication.headers()).doesNotContainKey("torg-retry-count")
                .containsEntry("ce-id", "id-1").containsEntry("torg-routing-key", "sample.thing.created");
        assertThat(publication.body()).isEqualTo(PERSONAL.getBytes(StandardCharsets.UTF_8));
        verify(channel).basicAck(7L, false);
        verifyNoMoreInteractions(channel);
        assertThat(meters.get(DeadLetterConsumer.PARKED).tag("subscription", "sub").counter().count()).isEqualTo(1);
        assertThat(meters.find(DeadLetterConsumer.RETRIED).counter()).isNull();
        assertThat(meters.find(DeadLetterConsumer.DROPPED).counter()).isNull();

        ILoggingEvent error = appender.list.getFirst();
        assertThat(error.getLevel()).isEqualTo(Level.ERROR);
        assertThat(keyValues(error)).containsEntry("subscription", "sub").containsEntry("eventId", "id-1")
                .containsEntry("eventType", "sample.type").containsEntry("eventSubject", "subject-1")
                .containsEntry("eventSource", "/sample").containsEntry("routingKey", "sample.thing.created")
                .containsEntry("retryCount", 3).containsEntry("deathReason", "rejected")
                .containsEntry("deathQueue", "app.sub").containsEntry("failureClass", "org.example.FailureException");
        assertThat(logged()).doesNotContain("Jane").doesNotContain("1984");
    }

    @Test
    void dropsAMessageIfParkingFailsLogsItAndAcknowledgesIt() throws IOException {
        failure = new DeadLetterPublishException("The broker returned the message as unroutable.");

        consumer().accept(MessageBuilder.withPayload(PERSONAL.getBytes(StandardCharsets.UTF_8))
                .copyHeaders(baseHeaders()).setHeader("torg-retry-count", 3).build());

        assertThat(publications).isEmpty();
        verify(channel).basicAck(7L, false);
        verifyNoMoreInteractions(channel);
        assertThat(meters.get(DeadLetterConsumer.DROPPED).tag("subscription", "sub").counter().count()).isEqualTo(1);
        assertThat(meters.find(DeadLetterConsumer.PARKED).counter()).isNull();
        assertThat(appender.list).extracting(ILoggingEvent::getLevel).containsExactly(Level.ERROR, Level.ERROR);
        assertThat(keyValues(appender.list.getLast()))
                .containsEntry("error", DeadLetterPublishException.class.getName());
        assertThat(logged()).doesNotContain("Jane").doesNotContain("1984").doesNotContain("unroutable");
    }

    @Test
    void waitsAndReturnsTheMessageToTheDeadLetterQueueIfTheRetryIsNotConfirmed() throws IOException {
        failure = new DeadLetterPublishException("Personal data of " + PERSONAL);

        consumer().accept(message(1));

        assertThat(publications).isEmpty();
        assertThat(pauses).containsExactly(Duration.ofSeconds(7));
        verify(channel).basicNack(7L, false, true);
        verifyNoMoreInteractions(channel);
        assertThat(meters.getMeters()).isEmpty();
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(keyValues(event)).containsEntry("error", DeadLetterPublishException.class.getName());
        });
        assertThat(logged()).doesNotContain("Jane").doesNotContain(PERSONAL);
    }

    @Test
    void stillReturnsTheMessageIfTheWaitIsInterrupted() throws IOException {
        failure = new IllegalStateException("broker");
        DeadLetterConsumer interrupted = new DeadLetterConsumer(ROUTE, publisher, List.of(guard), meters, duration -> {
            throw new InterruptedException();
        });

        interrupted.accept(message(0));

        assertThat(Thread.interrupted()).isTrue();
        verify(channel).basicNack(7L, false, true);
    }

    @Test
    void nacksOnlyTheRetryThatFailsNotTheParkingOfAnotherMessage() throws IOException {
        failure = new DeadLetterPublishException("x");
        failingRoutingKey = QUEUE + ".retry.1";

        consumer().accept(message(0));
        consumer().accept(message(3));

        verify(channel).basicNack(7L, false, true);
        verify(channel).basicAck(7L, false);
        assertThat(publications).extracting(Publication::routingKey).containsExactly(QUEUE + ".parked");
    }

    @Test
    void refusesAMessageWithoutTheManualAcknowledgementHeaders() {
        Message<byte[]> noChannel = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader(AmqpHeaders.CHANNEL).build();
        Message<byte[]> noTag = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .removeHeader(AmqpHeaders.DELIVERY_TAG).build();
        Message<byte[]> wrongTag = MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .setHeader(AmqpHeaders.DELIVERY_TAG, "7").build();

        for (Message<byte[]> message : List.of(noChannel, noTag, wrongTag)) {
            assertThatThrownBy(() -> consumer().accept(message)).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("MANUAL");
        }
        assertThat(publications).isEmpty();
    }

    @Test
    void reportsABrokenChannelWithoutTheMessageOfTheException() throws IOException {
        doThrow(new IOException(PERSONAL)).when(channel).basicAck(7L, false);
        assertThatThrownBy(() -> consumer().accept(message(0))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("acknowledgement failed").hasMessageContaining(IOException.class.getName())
                .hasMessageNotContaining("Jane");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void reportsAChannelThatCannotReturnTheMessage() throws IOException {
        failure = new DeadLetterPublishException("x");
        doThrow(new IOException(PERSONAL)).when(channel).basicNack(7L, false, true);
        assertThatThrownBy(() -> consumer().accept(message(0))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("return to the queue failed").hasMessageNotContaining("Jane");
    }

    @Test
    void shortensLongForeignHeaderValuesInTheLog() {
        consumer().accept(MessageBuilder.withPayload(new byte[0]).copyHeaders(baseHeaders())
                .setHeader("torg-retry-count", 3).setHeader("ce-subject", "s".repeat(500)).build());

        assertThat(keyValues(appender.list.getFirst()).get("eventSubject").toString()).hasSize(200);
        assertThat(publications.getFirst().headers()).containsEntry("ce-subject", "s".repeat(500));
    }

    @Test
    void sleepsWithThePauseOfTheModule() {
        assertThatCode(() -> DeadLetterConsumer.Pause.SLEEP.pause(Duration.ZERO)).doesNotThrowAnyException();
    }

    @Test
    void checksItsArguments() {
        assertThatThrownBy(() -> new DeadLetterConsumer(null, publisher, List.of(), meters, d -> { }))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterConsumer(ROUTE, null, List.of(), meters, d -> { }))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterConsumer(ROUTE, publisher, List.of(), null, d -> { }))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterConsumer(ROUTE, publisher, List.of(), meters, null))
                .isInstanceOf(NullPointerException.class);
    }

    private DeadLetterConsumer consumer() {
        return new DeadLetterConsumer(ROUTE, publisher, List.of(guard), meters, pauses::add);
    }

    private Message<byte[]> message(final Integer count) {
        MessageBuilder<byte[]> builder = MessageBuilder.withPayload(PERSONAL.getBytes(StandardCharsets.UTF_8))
                .copyHeaders(baseHeaders());
        if (count != null) {
            builder.setHeader("torg-retry-count", count);
        }
        return builder.build();
    }

    private Map<String, Object> baseHeaders() {
        return Map.of("ce-specversion", "1.0", "ce-id", "id-1", "ce-type", "sample.type", "ce-source", "/sample",
                "ce-subject", "subject-1", "torg-routing-key", "sample.thing.created",
                "contentType", "application/json", AmqpHeaders.CHANNEL, channel, AmqpHeaders.DELIVERY_TAG, 7L);
    }

    private String logged() {
        return appender.list.stream().map(event -> event.getFormattedMessage() + " " + keyValues(event))
                .reduce("", (left, right) -> left + "\n" + right);
    }

    private static Map<String, Object> keyValues(final ILoggingEvent event) {
        Map<String, Object> map = new java.util.HashMap<>();
        for (KeyValuePair pair : event.getKeyValuePairs()) {
            map.put(pair.key, pair.value);
        }
        return map;
    }

    private record Publication(String exchange, String routingKey, String contentType, Map<String, Object> headers,
                               byte[] body) {
    }
}
