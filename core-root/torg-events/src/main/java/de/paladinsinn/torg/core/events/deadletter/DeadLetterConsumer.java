/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import de.paladinsinn.torg.core.events.consumer.ConsumerContextGuard;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHeaders;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Reads the dead letter queue of one {@code group} subscription and retries each message with growing delays
 * (ADR-003). The consumer has the acknowledge mode {@code MANUAL}, because it decides for each message whether the
 * message leaves the queue.
 *
 * <ol>
 *     <li>A message whose newest {@code x-death} entry has the reason {@code expired} and the queue of the
 *     subscription ({@link DeadLetterRoute#queue()}) has outlived its time to live (AMQP property
 *     {@code expiration}). The consumer acknowledges and drops it, so it is neither retried nor parked. A message
 *     that expired in another queue, such as a retry queue, follows the steps below.</li>
 *     <li>The retry count is the header {@code torg-retry-count}; a missing, invalid, or negative value is 0.</li>
 *     <li>A message with a count below the number of delays is published to the retry exchange with the routing key
 *     {@code <queue-prefix><count + 1>} and the count {@code count + 1}. The retry queue holds it for its delay and
 *     dead-letters it back to the queue of the subscription. Then the consumer acknowledges the message.</li>
 *     <li>Any other message is logged at {@code ERROR} with its metadata, including the final retry count, published
 *     to the retry exchange with the parking routing key and without the header {@code torg-retry-count}, so a manual
 *     replay starts a full retry cycle, and acknowledged. If parking fails, the consumer logs this at
 *     {@code ERROR} and acknowledges the message anyway: it is dropped.</li>
 *     <li>If the broker does not confirm a retry, the consumer does not acknowledge the message. It waits for the
 *     requeue delay and returns the message to the dead letter queue, so it is tried again. The wait keeps the
 *     redelivery from becoming a tight loop. A quorum queue ends the repetition with its delivery limit.</li>
 * </ol>
 *
 * <p>The republished message has the body and all application headers of the received one, with the new retry count.
 * The consumer removes the headers that the broker or the binder added: {@code x-death}, {@code x-first-death-*},
 * {@code x-last-death-*}, {@code amqp_*}, {@code scst_*}, {@code id}, and {@code timestamp}. A republished
 * {@code x-death} would grow with every round, and the broker would have to re-encode its nested entries. If the
 * original routing key is missing in {@code torg-routing-key}, it is taken from {@code x-death}, so that the consumer
 * of the subscription can check it after the retry.</p>
 *
 * <p>The consumer runs with cleared contexts ({@link ConsumerContextGuard}). Logs name the subscription, {@code ce-id},
 * {@code ce-type}, {@code ce-subject}, {@code ce-source}, the routing key, the retry count, the reason and queue of
 * the first death, and the class of the failure, never the data and never the message of an exception: events carry
 * personal data. The counters {@value #RETRIED}, {@value #PARKED}, {@value #DROPPED}, and {@value #EXPIRED} have
 * only the tags
 * {@code subscription} and {@code attempt}, whose values come from the configuration.</p>
 */
@Slf4j
public class DeadLetterConsumer implements Consumer<Message<byte[]>> {
    /** Counter of retried messages, tags {@code subscription} and {@code attempt}. */
    public static final String RETRIED = "torg.events.dead.letter.retried";
    /** Counter of parked messages, tag {@code subscription}. */
    public static final String PARKED = "torg.events.dead.letter.parked";
    /** Counter of dropped messages, tag {@code subscription}. */
    public static final String DROPPED = "torg.events.dead.letter.dropped";
    /** Counter of messages dropped because they expired in the queue of the subscription, tag {@code subscription}. */
    public static final String EXPIRED = "torg.events.dead.letter.expired";
    /** The header of the broker that names the class of a failure, if the sender of the failure set it. */
    static final String EXCEPTION_CLASS = "x-exception-fqcn";

    private static final String X_DEATH = "x-death";
    private static final String REJECTED = "rejected";
    private static final String EXPIRED_REASON = "expired";
    private static final int MAX_LOGGED_LENGTH = 200;
    private static final List<String> BROKER_PREFIXES = List.of(X_DEATH, "x-first-death-", "x-last-death-", "amqp_",
            "scst_", "spring_json_header_types");
    private static final List<String> BINDER_HEADERS =
            List.of("id", "timestamp", AmqpHeaders.CONTENT_TYPE, "sourceData");

    /** Waits; {@link Thread#sleep(Duration)} outside of tests. */
    @FunctionalInterface
    public interface Pause {
        /** Sleeps the thread. */
        Pause SLEEP = Thread::sleep;

        /**
         * Waits.
         *
         * @param duration how long
         * @throws InterruptedException if the thread is interrupted
         */
        void pause(Duration duration) throws InterruptedException;
    }

    private final DeadLetterRoute route;
    private final ConfirmedPublisher publisher;
    private final List<ConsumerContextGuard> guards;
    private final MeterRegistry meters;
    private final Pause pause;

    /**
     * Creates the consumer.
     *
     * @param route     the names and limits of the subscription
     * @param publisher the publisher with confirms
     * @param guards    the context guards
     * @param meters    the meter registry
     * @param pause     the wait before a message returns to the dead letter queue
     */
    public DeadLetterConsumer(final DeadLetterRoute route, final ConfirmedPublisher publisher,
                              final List<ConsumerContextGuard> guards, final MeterRegistry meters, final Pause pause) {
        this.route = Objects.requireNonNull(route, "route");
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.guards = List.copyOf(guards);
        this.meters = Objects.requireNonNull(meters, "meters");
        this.pause = Objects.requireNonNull(pause, "pause");
    }

    @Override
    public void accept(final Message<byte[]> message) {
        ChannelAcknowledgement acknowledgement = ChannelAcknowledgement.from(message.getHeaders());
        clearContexts();
        try {
            Metadata metadata = Metadata.of(message.getHeaders());
            if (expiredInQueue(message.getHeaders())) {
                drop(metadata, acknowledgement);
            } else if (metadata.retryCount() < route.retries()) {
                retry(message, metadata, acknowledgement);
            } else {
                park(message, metadata, acknowledgement);
            }
        } finally {
            clearContexts();
        }
    }

    /** Whether the newest {@code x-death} entry says that the message expired in the queue of the subscription. */
    private boolean expiredInQueue(final MessageHeaders headers) {
        if (route.queue() == null || !(headers.get(X_DEATH) instanceof List<?> entries)) {
            return false;
        }
        return entries.stream().filter(Map.class::isInstance).map(Map.class::cast).findFirst()
                .filter(newest -> EXPIRED_REASON.equals(Metadata.text(newest.get("reason")))
                        && route.queue().equals(Metadata.text(newest.get("queue"))))
                .isPresent();
    }

    private void drop(final Metadata metadata, final ChannelAcknowledgement acknowledgement) {
        meters.counter(EXPIRED, "subscription", route.subscription()).increment();
        acknowledgement.accept();
        withMetadata(log.atInfo(), metadata).log("Event dropped: it expired in the queue of the subscription.");
    }

    private void retry(final Message<byte[]> message, final Metadata metadata,
                       final ChannelAcknowledgement acknowledgement) {
        int attempt = metadata.retryCount() + 1;
        try {
            publish(route.retryRoutingKey(attempt), message, metadata, attempt);
        } catch (RuntimeException exception) {
            withMetadata(log.atWarn(), metadata).addKeyValue("error", exception.getClass().getName())
                    .log("Event not retried: the broker did not take it. It returns to the dead letter queue.");
            giveBack(acknowledgement);
            return;
        }
        meters.counter(RETRIED, "subscription", route.subscription(), "attempt", String.valueOf(attempt)).increment();
        acknowledgement.accept();
        withMetadata(log.atInfo(), metadata).addKeyValue("attempt", attempt).log("Event sent to retry.");
    }

    private void park(final Message<byte[]> message, final Metadata metadata,
                      final ChannelAcknowledgement acknowledgement) {
        withMetadata(log.atError(), metadata)
                .log("Event failed after the last retry. It is moved to the parking queue.");
        try {
            publish(route.parkingRoutingKey(), message, metadata, null);
            meters.counter(PARKED, "subscription", route.subscription()).increment();
        } catch (RuntimeException exception) {
            meters.counter(DROPPED, "subscription", route.subscription()).increment();
            withMetadata(log.atError(), metadata).addKeyValue("error", exception.getClass().getName())
                    .log("Event dropped: the broker did not take the message for the parking queue.");
        }
        acknowledgement.accept();
    }

    private void publish(final String routingKey, final Message<byte[]> message, final Metadata metadata,
                         final Integer count) {
        Map<String, Object> headers = new LinkedHashMap<>();
        message.getHeaders().forEach((name, value) -> {
            Object converted = convert(name, value);
            if (converted != null) {
                headers.put(name, converted);
            }
        });
        if (count == null) {
            headers.remove(CloudEventHeaders.RETRY_COUNT);
        } else {
            headers.put(CloudEventHeaders.RETRY_COUNT, count);
        }
        if (metadata.originalRoutingKey() != null) {
            headers.put(CloudEventHeaders.ROUTING_KEY, metadata.originalRoutingKey());
        }
        publisher.publish(route.retryExchange(), routingKey, metadata.contentType(), headers, message.getPayload());
    }

    /** Returns the value for the AMQP header, or {@code null} if the header does not go on. */
    private static Object convert(final String name, final Object value) {
        if (BINDER_HEADERS.contains(name) || BROKER_PREFIXES.stream().anyMatch(name::startsWith)) {
            return null;
        }
        return switch (value) {
            case CharSequence text -> text.toString();
            case Number number -> number;
            case Boolean flag -> flag;
            case byte[] bytes -> bytes;
            default -> null;
        };
    }

    private void giveBack(final ChannelAcknowledgement acknowledgement) {
        try {
            pause.pause(route.requeueDelay());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        acknowledgement.requeue();
    }

    private LoggingEventBuilder withMetadata(final LoggingEventBuilder builder, final Metadata metadata) {
        return builder.addKeyValue("subscription", route.subscription())
                .addKeyValue("eventId", shorten(metadata.id()))
                .addKeyValue("eventType", shorten(metadata.type()))
                .addKeyValue("eventSubject", shorten(metadata.subject()))
                .addKeyValue("eventSource", shorten(metadata.source()))
                .addKeyValue("routingKey", shorten(metadata.routingKey()))
                .addKeyValue("retryCount", metadata.retryCount())
                .addKeyValue("deathReason", shorten(metadata.deathReason()))
                .addKeyValue("deathQueue", shorten(metadata.deathQueue()))
                .addKeyValue("failureClass", shorten(metadata.failureClass()));
    }

    /** Limits the length of a value from a foreign header, so it cannot flood the log. */
    private static String shorten(final String value) {
        return value != null && value.length() > MAX_LOGGED_LENGTH ? value.substring(0, MAX_LOGGED_LENGTH) : value;
    }

    private void clearContexts() {
        for (ConsumerContextGuard guard : guards) {
            guard.clear();
        }
    }

    /**
     * What the consumer reads from the headers of a message, without the data.
     *
     * @param retryCount         the retries made so far
     * @param id                 {@code ce-id}
     * @param type               {@code ce-type}
     * @param subject            {@code ce-subject}
     * @param source             {@code ce-source}
     * @param routingKey         the routing key for the log
     * @param originalRoutingKey the routing key to republish with, or {@code null} if none is known
     * @param contentType        the content type of the data
     * @param deathReason        the reason of the first death, or {@code null}
     * @param deathQueue         the queue of the first death, or {@code null}
     * @param failureClass       the class of the failure, or {@code null}
     */
    private record Metadata(int retryCount, String id, String type, String subject, String source, String routingKey,
                            String originalRoutingKey, String contentType, String deathReason, String deathQueue,
                            String failureClass) {

        static Metadata of(final MessageHeaders headers) {
            Map<String, Object> death = firstDeath(headers.get(X_DEATH));
            String original = text(headers.get(CloudEventHeaders.ROUTING_KEY));
            if (original == null) {
                original = firstRoutingKey(death);
            }
            String logged = original != null ? original : text(headers.get(AmqpHeaders.RECEIVED_ROUTING_KEY));
            String contentType = text(headers.get(AmqpHeaders.CONTENT_TYPE));
            return new Metadata(retryCount(headers.get(CloudEventHeaders.RETRY_COUNT)),
                    text(headers.get(CloudEventHeaders.ID)), text(headers.get(CloudEventHeaders.TYPE)),
                    text(headers.get(CloudEventHeaders.SUBJECT)), text(headers.get(CloudEventHeaders.SOURCE)), logged,
                    original, contentType, text(death.get("reason")), text(death.get("queue")),
                    text(headers.get(EXCEPTION_CLASS)));
        }

        private static int retryCount(final Object value) {
            long count = 0;
            if (value instanceof Number number) {
                count = number.longValue();
            } else if (value != null) {
                try {
                    count = Long.parseLong(value.toString().strip());
                } catch (NumberFormatException exception) {
                    count = 0;
                }
            }
            return (int) Math.max(0, Math.min(count, Integer.MAX_VALUE));
        }

        /** The entry for the rejection if there is one (the original delivery), otherwise the first entry. */
        private static Map<String, Object> firstDeath(final Object value) {
            Map<String, Object> first = Map.of();
            boolean found = false;
            if (value instanceof List<?> entries) {
                for (Object entry : entries) {
                    if (entry instanceof Map<?, ?> map) {
                        Map<String, Object> typed = new LinkedHashMap<>();
                        map.forEach((key, element) -> typed.put(String.valueOf(key), element));
                        if (!found) {
                            first = typed;
                            found = true;
                        }
                        if (REJECTED.equals(text(typed.get("reason")))) {
                            return typed;
                        }
                    }
                }
            }
            return first;
        }

        private static String firstRoutingKey(final Map<String, Object> death) {
            return death.get("routing-keys") instanceof List<?> keys && !keys.isEmpty()
                    ? text(keys.getFirst()) : null;
        }

        private static String text(final Object value) {
            if (value == null) {
                return null;
            }
            String text = value.toString();
            return text.isBlank() ? null : text;
        }
    }
}
