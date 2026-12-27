/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

import de.paladinsinn.torg.core.events.api.CloudEventAttributes;
import de.paladinsinn.torg.core.events.api.EventFilter;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.EventTypeDescriptor;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.Message;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Receives the CloudEvents of one subscription and publishes each accepted event as a local Spring event (ADR-003).
 *
 * <ol>
 *     <li>A message without valid CloudEvent attributes is acknowledged and skipped ({@code unreadable}).</li>
 *     <li>A routing key that matches none of the patterns of the subscription is skipped ({@code filtered}).</li>
 *     <li>An event that an {@link EventFilter} rejects is skipped ({@code filtered}).</li>
 *     <li>A CloudEvent type that the registry does not know is skipped ({@code unknown-type}). This is normal while a
 *     publisher sends two versions of an event.</li>
 *     <li>A known CloudEvent type that arrives with a routing key other than its own is skipped ({@code filtered}), so
 *     a message cannot pass the routing key filter under the name of another event.</li>
 *     <li>Data that cannot be read is a poison message: it is logged and acknowledged, because a retry cannot repair
 *     it ({@code unreadable}).</li>
 *     <li>A failing listener ({@code failed}): in the mode {@code group} the consumer throws
 *     {@link EventDeliveryException}, so the binder rejects the message without requeue and the broker dead-letters
 *     it. In the mode {@code broadcast} the failure is logged and the message acknowledged.</li>
 * </ol>
 *
 * <p>The delivery runs with cleared contexts ({@link ConsumerContextGuard}) and inside {@link RemoteEventScope}. Logs
 * name the subscription, the CloudEvent type, the id, and the subject, never the data: events carry personal data.
 * Neither logs nor the thrown exception contain the message of a listener exception, only its class. Every outcome is
 * counted in {@value #METRIC}; the type tag is {@value #UNKNOWN} for types the registry does not know.</p>
 */
@Slf4j
public class CloudEventConsumer implements Consumer<Message<byte[]>> {
    /** Counter of received events, tags {@code subscription}, {@code type}, and {@code outcome}. */
    public static final String METRIC = "torg.events.consumed";
    /** The type tag of events whose CloudEvent type the registry does not know. */
    public static final String UNKNOWN = "unknown";

    private final String subscription;
    private final DeliveryMode mode;
    private final List<RoutingKeyPattern> patterns;
    private final CloudEventMapper mapper;
    private final CloudEventTypeRegistry registry;
    private final List<EventFilter> filters;
    private final List<ConsumerContextGuard> guards;
    private final ApplicationEventPublisher publisher;
    private final MeterRegistry meters;
    private final Set<String> internalRoutingKeys;

    /**
     * Creates the consumer for a subscription without queues for the dead letter handling.
     *
     * @param subscription the name of the subscription
     * @param mode         the delivery mode
     * @param patterns     the routing key patterns of the subscription
     * @param mapper       the CloudEvent mapper
     * @param registry     the registered event types
     * @param filters      the additional filters
     * @param guards       the context guards
     * @param publisher    the Spring event publisher
     * @param meters       the meter registry
     */
    @SuppressWarnings("java:S107") // the collaborators of one subscription; a parameter object would only hide them
    public CloudEventConsumer(final String subscription, final DeliveryMode mode,
                              final List<RoutingKeyPattern> patterns, final CloudEventMapper mapper,
                              final CloudEventTypeRegistry registry, final List<EventFilter> filters,
                              final List<ConsumerContextGuard> guards, final ApplicationEventPublisher publisher,
                              final MeterRegistry meters) {
        this(subscription, mode, patterns, mapper, registry, filters, guards, publisher, meters, Set.of());
    }

    /**
     * Creates the consumer.
     *
     * @param subscription        the name of the subscription
     * @param mode                the delivery mode
     * @param patterns            the routing key patterns of the subscription
     * @param mapper              the CloudEvent mapper
     * @param registry            the registered event types
     * @param filters             the additional filters
     * @param guards              the context guards
     * @param publisher           the Spring event publisher
     * @param meters              the meter registry
     * @param internalRoutingKeys the names of the queues of the subscription (queue, parking queue, dead letter
     *                            queue, retry queues): a message that arrives with one of them as routing key was
     *                            retried or replayed, and its original routing key is in {@code torg-routing-key}
     */
    @SuppressWarnings("java:S107") // the collaborators of one subscription; a parameter object would only hide them
    public CloudEventConsumer(final String subscription, final DeliveryMode mode,
                              final List<RoutingKeyPattern> patterns, final CloudEventMapper mapper,
                              final CloudEventTypeRegistry registry, final List<EventFilter> filters,
                              final List<ConsumerContextGuard> guards, final ApplicationEventPublisher publisher,
                              final MeterRegistry meters, final Set<String> internalRoutingKeys) {
        this.internalRoutingKeys = Collections.unmodifiableSet(new HashSet<>(internalRoutingKeys));
        this.subscription = Objects.requireNonNull(subscription, "subscription");
        this.mode = Objects.requireNonNull(mode, "mode");
        this.patterns = List.copyOf(patterns);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.filters = List.copyOf(filters);
        this.guards = List.copyOf(guards);
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.meters = Objects.requireNonNull(meters, "meters");
    }

    @Override
    public void accept(final Message<byte[]> message) {
        Optional<CloudEventAttributes> read = mapper.attributes(message.getHeaders(), internalRoutingKeys);
        if (read.isEmpty()) {
            count(null, "unreadable");
            log.atWarn().addKeyValue("subscription", subscription)
                    .log("Event ignored: the CloudEvent attributes are missing or invalid.");
            return;
        }
        CloudEventAttributes attributes = read.get();
        if (internalRoutingKeys.contains(attributes.routingKey())) {
            // A replayed message without torg-routing-key: the original routing key is unknown. Acknowledging it
            // would lose it, so the broker dead-letters it; it is parked after the retries.
            count(attributes.type(), "failed");
            log.atWarn().addKeyValue("subscription", subscription).addKeyValue("eventType", attributes.type())
                    .addKeyValue("eventId", attributes.id())
                    .log("Event rejected: it came back through a queue of the subscription without torg-routing-key.");
            throw new EventDeliveryException(attributes.id(), attributes.type(),
                    "the original routing key is unknown.");
        }
        if (!RoutingKeyPattern.anyMatches(patterns, attributes.routingKey()) || !filtersAccept(attributes)) {
            count(attributes.type(), "filtered");
            log.atDebug().addKeyValue("subscription", subscription).addKeyValue("eventType", attributes.type())
                    .addKeyValue("eventId", attributes.id()).log("Event skipped by the filters.");
            return;
        }
        Optional<EventTypeDescriptor> descriptor = registry.byType(attributes.type());
        if (descriptor.isEmpty()) {
            count(attributes.type(), "unknown-type");
            log.atDebug().addKeyValue("subscription", subscription).addKeyValue("eventType", attributes.type())
                    .addKeyValue("eventId", attributes.id()).log("Event skipped: unknown CloudEvent type.");
            return;
        }
        if (!descriptor.get().routingKey().equals(attributes.routingKey())) {
            count(attributes.type(), "filtered");
            log.atDebug().addKeyValue("subscription", subscription).addKeyValue("eventType", attributes.type())
                    .addKeyValue("eventId", attributes.id()).addKeyValue("routingKey", attributes.routingKey())
                    .log("Event skipped: the routing key does not belong to the CloudEvent type.");
            return;
        }
        Object event;
        try {
            event = mapper.data(message, descriptor.get().javaType());
        } catch (RuntimeException exception) {
            count(attributes.type(), "unreadable");
            log.atWarn().addKeyValue("subscription", subscription).addKeyValue("eventType", attributes.type())
                    .addKeyValue("eventId", attributes.id()).addKeyValue("eventSubject", attributes.subject())
                    .addKeyValue("error", exception.getClass().getName())
                    .log("Event ignored: the data cannot be read.");
            return;
        }
        deliver(attributes, event);
    }

    private void deliver(final CloudEventAttributes attributes, final Object event) {
        clearContexts();
        try {
            RemoteEventScope.run(() -> publisher.publishEvent(event));
            count(attributes.type(), "delivered");
        } catch (RuntimeException exception) {
            count(attributes.type(), "failed");
            log.atWarn().addKeyValue("subscription", subscription).addKeyValue("eventType", attributes.type())
                    .addKeyValue("eventId", attributes.id()).addKeyValue("eventSubject", attributes.subject())
                    .addKeyValue("error", exception.getClass().getName())
                    .log("Event listener failed.");
            if (mode == DeliveryMode.GROUP) {
                throw new EventDeliveryException(attributes.id(), attributes.type(), exception);
            }
        } finally {
            clearContexts();
        }
    }

    private boolean filtersAccept(final CloudEventAttributes attributes) {
        for (EventFilter filter : filters) {
            boolean accepted;
            try {
                accepted = filter.accepts(subscription, attributes);
            } catch (RuntimeException exception) {
                accepted = false;
            }
            if (!accepted) {
                return false;
            }
        }
        return true;
    }

    private void clearContexts() {
        for (ConsumerContextGuard guard : guards) {
            guard.clear();
        }
    }

    /**
     * Counts an outcome. A type that the registry does not know becomes {@value #UNKNOWN}, so foreign headers cannot
     * create new time series.
     */
    private void count(final String type, final String outcome) {
        String tag = type != null && registry.byType(type).isPresent() ? type : UNKNOWN;
        meters.counter(METRIC, "subscription", subscription, "type", tag, "outcome", outcome).increment();
    }
}
