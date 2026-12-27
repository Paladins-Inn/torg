/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncProperties;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.cloud.stream.config.ListenerContainerCustomizer;

import java.time.Clock;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Lets a starting replica replay only the replay window of the stream queue (ADR-003): the
 * consumer argument {@code x-stream-offset} is the timestamp {@code now - replayWindow}. Older state is already in
 * the sessions. Other bindings stay untouched. The binder passes the
 * queue name as destination name and the group; the group is matched.
 *
 * <p><b>Not wired any more</b> since the move of the cluster events to {@code torg-events} (ADR-003). The class is
 * removed with the transition code of the former format in the next release; its test goes with it after approval.</p>
 */
@Deprecated(forRemoval = true)
public class ClusterEventStreamOffsetCustomizer implements ListenerContainerCustomizer<MessageListenerContainer> {

    /** Consumer argument that selects the start of a stream consumer. */
    public static final String STREAM_OFFSET = "x-stream-offset";

    private final LibrarySyncProperties properties;
    private final Clock clock;
    private final String queue;

    /**
     * Creates the customizer.
     *
     * @param properties library sync timing, provides the replay window
     * @param clock      clock for the start time
     * @param messaging  broker names, provide the stream queue (the binding group)
     */
    // Explicit constructor: the queue is derived from the messaging properties, and the tests pin the null checks.
    public ClusterEventStreamOffsetCustomizer(final LibrarySyncProperties properties, final Clock clock,
                                              final ClusterEventMessagingProperties messaging) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.queue = Objects.requireNonNull(messaging, "messaging").queue();
    }

    @Override
    public void configure(final MessageListenerContainer container, final String destinationName,
                          final String group) {
        if (!queue.equals(group) || !(container instanceof AbstractMessageListenerContainer listenerContainer)) {
            return;
        }
        Map<String, Object> arguments = new HashMap<>();
        if (listenerContainer.getConsumerArguments() != null) {
            arguments.putAll(listenerContainer.getConsumerArguments());
        }
        arguments.put(STREAM_OFFSET, Date.from(clock.instant().minus(properties.replayWindow())));
        listenerContainer.setConsumerArguments(arguments);
    }
}
