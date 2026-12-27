/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ReturnListener;
import org.springframework.amqp.rabbit.core.RabbitOperations;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Publishes with publisher confirms and the flag {@code mandatory} on a channel of its own call, whatever the
 * connection factory of the application is configured with. The call returns only if the broker confirmed the message
 * and did not return it as unroutable. Otherwise it throws {@link DeadLetterPublishException}, so the caller knows that
 * the message is not in a queue.
 */
public class RabbitConfirmedPublisher implements ConfirmedPublisher {
    /** The AMQP delivery mode {@code persistent}. */
    private static final int PERSISTENT = 2;

    private final RabbitOperations operations;
    private final Duration timeout;

    /**
     * Creates the publisher.
     *
     * @param operations the template of the application's connection
     * @param timeout    how long to wait for the confirm
     */
    public RabbitConfirmedPublisher(final RabbitOperations operations, final Duration timeout) {
        this.operations = Objects.requireNonNull(operations, "operations");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    @Override
    public void publish(final String exchange, final String routingKey, final String contentType,
                        final Map<String, Object> headers, final byte[] body) {
        AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder().contentType(contentType)
                .deliveryMode(PERSISTENT).headers(headers).build();
        String failure;
        try {
            failure = operations.execute(channel -> publishAndConfirm(channel, exchange, routingKey, properties, body));
        } catch (RuntimeException exception) {
            failure = "The broker could not be reached: " + exception.getClass().getName() + ".";
        }
        if (failure != null) {
            throw new DeadLetterPublishException(failure);
        }
    }

    /** Returns the reason of the failure, or {@code null} if the broker confirmed the message. */
    private String publishAndConfirm(final Channel channel, final String exchange, final String routingKey,
                                     final AMQP.BasicProperties properties, final byte[] body) {
        AtomicBoolean returned = new AtomicBoolean();
        ReturnListener listener = (code, text, returnedExchange, returnedKey, returnedProperties, returnedBody) ->
                returned.set(true);
        try {
            channel.confirmSelect();
            channel.addReturnListener(listener);
            channel.basicPublish(exchange, routingKey, true, properties, body);
            channel.waitForConfirmsOrDie(timeout.toMillis());
            return returned.get() ? "The broker returned the message as unroutable." : null;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return "The wait for the confirm of the broker was interrupted.";
        } catch (IOException | TimeoutException exception) {
            return "The broker did not confirm the message: " + exception.getClass().getName() + ".";
        } finally {
            channel.removeReturnListener(listener);
        }
    }
}
