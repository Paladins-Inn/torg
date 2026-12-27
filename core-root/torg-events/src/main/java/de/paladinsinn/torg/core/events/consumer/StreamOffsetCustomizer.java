/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.cloud.stream.config.ListenerContainerCustomizer;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Sets the start offset of the consumers of the {@code broadcast} subscriptions (ADR-003). The subscriptions read
 * their stream queues over AMQP 0-9-1, and the binder has no property for consumer arguments, so the customizer sets
 * {@code x-stream-offset} on the listener container of each stream queue. An offset of digits is sent as a number;
 * {@code first}, {@code last}, {@code next}, and intervals such as {@code 10m} are sent as text, and RabbitMQ resolves an
 * interval relative to the start of the consumer. Other containers stay untouched. The binder passes the queue name as
 * the group.
 */
public class StreamOffsetCustomizer implements ListenerContainerCustomizer<MessageListenerContainer> {
    /** The consumer argument that selects the start of a stream consumer. */
    public static final String STREAM_OFFSET = "x-stream-offset";

    private final Map<String, String> offsets;

    /**
     * Creates the customizer.
     *
     * @param offsets the start offset by stream queue
     */
    public StreamOffsetCustomizer(final Map<String, String> offsets) {
        this.offsets = Map.copyOf(Objects.requireNonNull(offsets, "offsets"));
    }

    @Override
    public void configure(final MessageListenerContainer container, final String destinationName,
                          final String group) {
        String offset = group == null ? null : offsets.get(group);
        if (offset == null || !(container instanceof AbstractMessageListenerContainer listenerContainer)) {
            return;
        }
        Map<String, Object> arguments = new HashMap<>(listenerContainer.getConsumerArguments());
        arguments.put(STREAM_OFFSET, offset.chars().allMatch(Character::isDigit) ? Long.valueOf(offset) : offset);
        listenerContainer.setConsumerArguments(arguments);
    }
}
