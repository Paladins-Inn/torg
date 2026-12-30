/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.api.EventFilter;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.consumer.CloudEventConsumer;
import de.paladinsinn.torg.core.events.consumer.ConsumerContextGuard;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.deadletter.DeadLetterConsumer;
import de.paladinsinn.torg.core.events.deadletter.DeadLetterRoute;
import de.paladinsinn.torg.core.events.deadletter.RabbitConfirmedPublisher;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Creates the consumers of a subscription (ADR-003). {@link SubscriptionConsumerRegistrar} registers one bean per
 * subscription, named like the subscription, whose factory method is {@link #create(String)}, and for a subscription
 * with {@code retry.enabled} one more bean named {@code <name>-dlq} whose factory method is
 * {@link #createDeadLetterConsumer(String)}.
 */
@RequiredArgsConstructor
public class SubscriptionConsumerFactory {
    private final TorgEventsProperties properties;
    private final CloudEventMapper mapper;
    private final CloudEventTypeRegistry registry;
    private final ObjectProvider<EventFilter> filters;
    private final ObjectProvider<ConsumerContextGuard> guards;
    private final ApplicationEventPublisher publisher;
    private final MeterRegistry meters;
    private final ObjectProvider<ConnectionFactory> connections;
    private final Environment environment;

    /**
     * Creates the consumer of a subscription.
     *
     * @param name the name of the subscription
     * @return the consumer
     */
    public CloudEventConsumer create(final String name) {
        TorgEventsProperties.Subscription subscription = properties.getSubscriptions().get(name);
        return new CloudEventConsumer(name, subscription.getDelivery(), subscription.patterns(), mapper, registry,
                filters.orderedStream().toList(), guards.orderedStream().toList(), publisher, meters,
                subscription.internalRoutingKeys(name, environment.getProperty("spring.application.name")));
    }

    /**
     * Creates the consumer of the dead letter queue of a subscription with {@code retry.enabled}.
     *
     * @param name the name of the subscription
     * @return the dead letter consumer
     * @throws IllegalStateException if the application has no AMQP connection factory
     */
    public DeadLetterConsumer createDeadLetterConsumer(final String name) {
        TorgEventsProperties.Subscription subscription = properties.getSubscriptions().get(name);
        TorgEventsProperties.Retry retry = subscription.getRetry();
        ConnectionFactory connection = connections.getIfAvailable();
        if (connection == null) {
            throw new IllegalStateException("torg.events.subscriptions." + name + ".retry.enabled needs an AMQP "
                    + "connection factory (spring.rabbitmq.*).");
        }
        String queue = subscription.effectiveQueue(name, environment.getProperty("spring.application.name"));
        DeadLetterRoute route = new DeadLetterRoute(name, retry.effectiveExchange(queue),
                retry.effectiveQueuePrefix(queue), retry.getDelays().size(), retry.effectiveParkingRoutingKey(queue),
                retry.getRequeueDelay(), retry.getConfirmTimeout(), queue);
        return new DeadLetterConsumer(route,
                new RabbitConfirmedPublisher(new RabbitTemplate(connection), retry.getConfirmTimeout()),
                guards.orderedStream().toList(), meters, DeadLetterConsumer.Pause.SLEEP);
    }
}
