/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.cloudevents;

import de.paladinsinn.torg.core.events.api.CloudEventAttributes;
import de.paladinsinn.torg.core.events.api.CloudEventMessageHeaders;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventTimeToLive;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.EventTypeDescriptor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Converts between event objects and CloudEvent messages in the binary content mode (ADR-003): the attributes are the
 * {@code ce-*} headers of {@link CloudEventHeaders}, and the data is the event as JSON.
 */
public final class CloudEventMapper {
    /** The header names that an event MUST NOT set itself, in lower case. */
    private static final Set<String> RESERVED_HEADERS = Set.of(CloudEventHeaders.SPEC_VERSION, CloudEventHeaders.ID,
            CloudEventHeaders.SOURCE, CloudEventHeaders.TYPE, CloudEventHeaders.SUBJECT, CloudEventHeaders.TIME,
            CloudEventHeaders.CONTENT_TYPE.toLowerCase(Locale.ROOT), MessageHeaders.ID, MessageHeaders.TIMESTAMP);
    /** The prefixes of the header names that an event MUST NOT set itself, in lower case. */
    private static final List<String> RESERVED_PREFIXES = List.of("torg-", "amqp_", "scst_", "x-");

    private final JsonMapper mapper;
    private final CloudEventTypeRegistry registry;
    private final String source;
    private final Clock clock;
    private final Supplier<UUID> ids;

    /**
     * Creates the mapper.
     *
     * @param mapper   the JSON mapper of the application
     * @param registry the registered event types
     * @param source   the CloudEvent source of the sending system, for example {@code /dcis}
     * @param clock    the clock of {@code ce-time}
     * @param ids      the generator of {@code ce-id}
     */
    public CloudEventMapper(final JsonMapper mapper, final CloudEventTypeRegistry registry, final String source,
                            final Clock clock, final Supplier<UUID> ids) {
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.source = Objects.requireNonNull(source, "source");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    /**
     * Writes an event as a CloudEvent message.
     *
     * An event that implements {@link CloudEventTimeToLive} gets the header {@value CloudEventHeaders#EXPIRATION}
     * with its time to live in milliseconds; the interceptor of the output binding moves it into
     * {@value CloudEventHeaders#AMQP_EXPIRATION}. An event that implements {@link CloudEventMessageHeaders} gets its
     * additional headers.
     *
     * @param event the event; its class MUST be registered
     * @return the message with the JSON data and the {@code ce-*} headers
     * @throws IllegalArgumentException if the class of the event is not registered, if its time to live is shorter
     *     than one millisecond, or if an additional header has a reserved or blank name or no value
     */
    public Message<byte[]> toMessage(final Object event) {
        EventTypeDescriptor descriptor = registry.byClass(event.getClass()).orElseThrow(() ->
                new IllegalArgumentException(event.getClass().getName() + " is no registered event type."));
        MessageBuilder<byte[]> builder = MessageBuilder.withPayload(mapper.writeValueAsBytes(event))
                .setHeader(CloudEventHeaders.SPEC_VERSION, CloudEventHeaders.SPEC_VERSION_1_0)
                .setHeader(CloudEventHeaders.ID, ids.get().toString())
                .setHeader(CloudEventHeaders.SOURCE, source)
                .setHeader(CloudEventHeaders.TYPE, descriptor.type())
                .setHeader(CloudEventHeaders.TIME, DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
                        OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS)))
                .setHeader(CloudEventHeaders.CONTENT_TYPE, CloudEventHeaders.JSON)
                .setHeader(CloudEventHeaders.ROUTING_KEY, descriptor.routingKey());
        if (event instanceof CloudEventSubject subject && subject.cloudEventSubject() != null) {
            builder.setHeader(CloudEventHeaders.SUBJECT, subject.cloudEventSubject());
        }
        if (event instanceof CloudEventTimeToLive expiring && expiring.timeToLive() != null) {
            builder.setHeader(CloudEventHeaders.EXPIRATION, expiration(expiring.timeToLive()));
        }
        if (event instanceof CloudEventMessageHeaders additional && additional.messageHeaders() != null) {
            additional.messageHeaders().forEach((name, value) -> builder.setHeader(checkedName(name), checkedValue(name,
                    value)));
        }
        return builder.build();
    }

    private static String expiration(final Duration timeToLive) {
        long millis = timeToLive.toMillis();
        if (millis < 1) {
            throw new IllegalArgumentException("The time to live must be at least one millisecond.");
        }
        return Long.toString(millis);
    }

    private static String checkedName(final String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A header needs a name.");
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (RESERVED_HEADERS.contains(lower) || RESERVED_PREFIXES.stream().anyMatch(lower::startsWith)) {
            throw new IllegalArgumentException("The header " + name + " is reserved.");
        }
        return name;
    }

    private static String checkedValue(final String name, final String value) {
        if (value == null) {
            throw new IllegalArgumentException("The header " + name + " has no value.");
        }
        return value;
    }

    /**
     * Reads the attributes of a received message.
     *
     * @param headers the message headers
     * @return the attributes, or empty if the specification version is not {@code 1.0}, if {@code ce-id},
     *     {@code ce-source}, or {@code ce-type} is missing, or if {@code ce-time} is no ISO 8601 time
     * @see #attributes(MessageHeaders, Set)
     */
    public Optional<CloudEventAttributes> attributes(final MessageHeaders headers) {
        return attributes(headers, Set.of());
    }

    /**
     * Reads the attributes of a received message. The routing key is the AMQP routing key that the broker delivered
     * the message with. A message that returns to the queue of the subscription arrives with the name of a queue of
     * the subscription as routing key: a retried message (dead letter exchange of the retry queue), or a replayed one
     * (a shovel from the parking queue). Then the routing key is the original one in the header
     * {@code torg-routing-key}, which the dead letter component keeps.
     *
     * @param headers             the message headers
     * @param internalRoutingKeys the names of the queues of the subscription: the queue, the parking queue, the dead
     *                            letter queue, and the retry queues
     * @return the attributes, or empty if the specification version is not {@code 1.0}, if {@code ce-id},
     *     {@code ce-source}, or {@code ce-type} is missing, or if {@code ce-time} is no ISO 8601 time. If the routing
     *     key is the name of an internal queue and the header is missing, the routing key is that name, so the caller
     *     can see that the original key is unknown.
     */
    public Optional<CloudEventAttributes> attributes(final MessageHeaders headers,
                                                     final Set<String> internalRoutingKeys) {
        String id = text(headers, CloudEventHeaders.ID);
        String eventSource = text(headers, CloudEventHeaders.SOURCE);
        String type = text(headers, CloudEventHeaders.TYPE);
        if (!CloudEventHeaders.SPEC_VERSION_1_0.equals(text(headers, CloudEventHeaders.SPEC_VERSION))
                || id == null || eventSource == null || type == null) {
            return Optional.empty();
        }
        String time = text(headers, CloudEventHeaders.TIME);
        OffsetDateTime parsedTime;
        try {
            parsedTime = time == null ? null : OffsetDateTime.parse(time);
        } catch (DateTimeParseException exception) {
            return Optional.empty();
        }
        return Optional.of(new CloudEventAttributes(id, eventSource, type, text(headers, CloudEventHeaders.SUBJECT),
                parsedTime, routingKey(headers, internalRoutingKeys)));
    }

    /**
     * Reads the data of a received message.
     *
     * @param message  the message
     * @param javaType the registered class of its CloudEvent type
     * @param <T>      the event class
     * @return the event
     * @throws tools.jackson.core.JacksonException if the data cannot be read
     */
    public <T> T data(final Message<byte[]> message, final Class<T> javaType) {
        return mapper.readValue(message.getPayload(), javaType);
    }

    private static String routingKey(final MessageHeaders headers, final Set<String> internalRoutingKeys) {
        String original = text(headers, CloudEventHeaders.ROUTING_KEY);
        String received = text(headers, CloudEventHeaders.RECEIVED_ROUTING_KEY);
        if (original != null && received != null && internalRoutingKeys.contains(received)) {
            return original;
        }
        return received != null ? received : original;
    }

    private static String text(final MessageHeaders headers, final String name) {
        Object value = headers.get(name);
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.isBlank() ? null : text;
    }
}
